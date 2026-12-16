import { useEffect, useState } from 'react';
import { Alert, Button, Descriptions, Form, Input, Modal, Radio, Segmented, Space, Table, Tag, Typography, message } from 'antd';
import type { TableProps } from 'antd';
import dayjs from 'dayjs';
import { Link } from 'react-router-dom';
import { adminReportService } from '../../services/adminReportService';
import type { AdminReport, ReportAction, ReportResult, ReportStatus } from '../../services/adminReportService';
import { reportErrorMessage, reportReasonLabels } from '../../services/reportService';

type StatusFilter = ReportStatus | 'ALL';

interface HandleValues {
  result: ReportResult;
  actionTaken: ReportAction;
  handlerNote: string;
}

const resultLabels: Record<ReportResult, string> = { VALID: 'Hợp lệ', REJECTED: 'Bác bỏ' };
const actionLabels: Record<ReportAction, string> = {
  NONE: 'Không xử lý thêm',
  REMOVE_PRODUCT: 'Gỡ sản phẩm',
  LOCK_ACCOUNT: 'Khóa tài khoản',
};

// UC21 Màn hình Admin xử lý báo cáo vi phạm do người dùng gửi ở UC17.
export default function AdminReportsPage() {
  const [form] = Form.useForm<HandleValues>();
  const [status, setStatus] = useState<StatusFilter>('PENDING');
  const [items, setItems] = useState<AdminReport[]>([]);
  const [page, setPage] = useState(1);
  const [totalItems, setTotalItems] = useState(0);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);
  const [selected, setSelected] = useState<AdminReport | null>(null);
  const [saving, setSaving] = useState(false);
  const result = Form.useWatch('result', form);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setLoadError(null);
    void adminReportService
      .list({ status: status === 'ALL' ? undefined : status, page, size: 10 })
      .then((data) => {
        if (!active) return;
        setItems(data.items);
        setTotalItems(data.totalItems);
      })
      .catch((e: unknown) => active && setLoadError(reportErrorMessage(e, 'Không tải được danh sách báo cáo.')))
      .finally(() => active && setLoading(false));
    return () => {
      active = false;
    };
  }, [status, page, reloadKey]);

  const open = (report: AdminReport) => {
    form.resetFields();
    form.setFieldsValue({ result: 'VALID', actionTaken: 'NONE' });
    setSelected(report);
  };

  const submit = async (values: HandleValues) => {
    if (!selected) return;
    setSaving(true);
    try {
      await adminReportService.handle(selected.id, {
        result: values.result,
        actionTaken: values.result === 'REJECTED' ? 'NONE' : values.actionTaken,
        handlerNote: values.handlerNote.trim(),
      });
      message.success('Đã ghi nhận kết quả xử lý. Người báo cáo sẽ nhận được thông báo.');
      setSelected(null);
      setReloadKey((k) => k + 1);
    } catch (e) {
      message.error(reportErrorMessage(e, 'Không lưu được kết quả xử lý.'));
    } finally {
      setSaving(false);
    }
  };

  const target = (r: AdminReport) =>
    r.targetType === 'PRODUCT' ? (
      <Link to={`/products/${r.productId}`} target="_blank">{r.productName ?? `Sản phẩm #${r.productId}`}</Link>
    ) : (
      <span>{r.reportedUserName ?? `Người dùng #${r.reportedUserId}`}</span>
    );

  const columns: TableProps<AdminReport>['columns'] = [
    { title: 'Mã', dataIndex: 'id', width: 70 },
    { title: 'Thời gian', dataIndex: 'createdAt', width: 150, render: (v: string) => dayjs(v).format('DD/MM/YYYY HH:mm') },
    { title: 'Loại', dataIndex: 'targetType', width: 110, render: (v: string) => (v === 'PRODUCT' ? 'Sản phẩm' : 'Người dùng') },
    { title: 'Đối tượng', key: 'target', render: (_: unknown, r) => target(r) },
    { title: 'Lý do', dataIndex: 'reason', render: (v: keyof typeof reportReasonLabels) => reportReasonLabels[v] },
    { title: 'Người báo cáo', dataIndex: 'reporterName', render: (v: string | null, r) => v ?? `#${r.reporterId}` },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      width: 130,
      render: (v: ReportStatus, r) =>
        v === 'PENDING' ? <Tag color="orange">Chờ xử lý</Tag> : <Tag color={r.result === 'VALID' ? 'green' : 'default'}>Đã xử lý</Tag>,
    },
    { title: '', key: 'action', width: 110, render: (_: unknown, r) => <Button size="small" onClick={() => open(r)}>{r.status === 'PENDING' ? 'Xử lý' : 'Xem'}</Button> },
  ];

  const pending = selected?.status === 'PENDING';

  return (
    <Space direction="vertical" size="middle" style={{ width: '100%' }}>
      <Typography.Title level={3} style={{ margin: 0 }}>Báo cáo vi phạm</Typography.Title>
      <Segmented
        value={status}
        onChange={(v) => { setStatus(v as StatusFilter); setPage(1); }}
        options={[{ label: 'Chờ xử lý', value: 'PENDING' }, { label: 'Đã xử lý', value: 'RESOLVED' }, { label: 'Tất cả', value: 'ALL' }]}
      />
      {loadError && <Alert type="error" showIcon message={loadError} action={<Button size="small" onClick={() => setReloadKey((k) => k + 1)}>Thử lại</Button>} />}
      <Table<AdminReport>
        rowKey="id"
        loading={loading}
        columns={columns}
        dataSource={items}
        locale={{ emptyText: 'Không có báo cáo nào.' }}
        pagination={{ current: page, pageSize: 10, total: totalItems, showSizeChanger: false, onChange: setPage }}
      />
      <Modal
        title={selected ? `Báo cáo #${selected.id}` : ''}
        open={!!selected}
        onCancel={() => setSelected(null)}
        onOk={pending ? () => form.submit() : () => setSelected(null)}
        okText={pending ? 'Lưu kết quả' : 'Đóng'}
        cancelText="Hủy bỏ"
        cancelButtonProps={pending ? undefined : { style: { display: 'none' } }}
        confirmLoading={saving}
        destroyOnHidden
        forceRender
        width={640}
      >
        {selected && (
          <Descriptions column={1} size="small" bordered style={{ marginBottom: 16 }}>
            <Descriptions.Item label="Đối tượng">{target(selected)}</Descriptions.Item>
            <Descriptions.Item label="Lý do">{reportReasonLabels[selected.reason]}</Descriptions.Item>
            <Descriptions.Item label="Nội dung">{selected.description || '(Không có nội dung bổ sung)'}</Descriptions.Item>
            <Descriptions.Item label="Người báo cáo">{selected.reporterName ?? `#${selected.reporterId}`}</Descriptions.Item>
            {!pending && (
              <>
                <Descriptions.Item label="Kết quả">{selected.result ? resultLabels[selected.result] : ''}</Descriptions.Item>
                <Descriptions.Item label="Hành động">{selected.actionTaken ? actionLabels[selected.actionTaken] : ''}</Descriptions.Item>
                <Descriptions.Item label="Ghi chú xử lý">{selected.handlerNote}</Descriptions.Item>
              </>
            )}
          </Descriptions>
        )}
        {pending && (
          <Form<HandleValues> form={form} layout="vertical" onFinish={submit} preserve={false}>
            <Form.Item label="Kết quả xác minh" name="result" rules={[{ required: true }]}>
              <Radio.Group>
                <Radio value="VALID">Báo cáo hợp lệ</Radio>
                <Radio value="REJECTED">Bác bỏ báo cáo</Radio>
              </Radio.Group>
            </Form.Item>
            {result === 'VALID' && (
              <Form.Item label="Hành động" name="actionTaken">
                <Radio.Group>
                  <Radio value="NONE">Chỉ ghi nhận</Radio>
                  <Radio value="LOCK_ACCOUNT">Khóa tài khoản vi phạm</Radio>
                </Radio.Group>
              </Form.Item>
            )}
            {selected?.targetType === 'PRODUCT' && result === 'VALID' && (
              <Typography.Paragraph type="secondary">
                Muốn gỡ sản phẩm, dùng màn hình Kiểm duyệt sản phẩm. Kết quả ở đây chỉ ghi nhận báo cáo.
              </Typography.Paragraph>
            )}
            <Form.Item
              label="Ghi chú xử lý"
              name="handlerNote"
              rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập ghi chú xử lý.' }, { max: 1000, message: 'Tối đa 1000 ký tự.' }]}
            >
              <Input.TextArea rows={3} showCount maxLength={1000} placeholder="Ghi lại căn cứ và kết luận của bạn" />
            </Form.Item>
          </Form>
        )}
      </Modal>
    </Space>
  );
}
