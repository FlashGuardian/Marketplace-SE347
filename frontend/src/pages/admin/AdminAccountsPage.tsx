import { useCallback, useEffect, useState } from 'react';
import { Alert, Button, Descriptions, Form, Input, Modal, Popconfirm, Segmented, Space, Table, Tag, Typography, message } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { SearchOutlined } from '@ant-design/icons';
import {
  adminAccountService,
  readAccountError,
  type AccountStatus,
  type AdminAccount,
  type AdminAccountDetails,
} from '../../services/adminAccountService';

const PAGE_SIZE = 10;
const statusFilters = [
  { label: 'Tất cả', value: 'ALL' },
  { label: 'Đang hoạt động', value: 'ACTIVE' },
  { label: 'Đã khóa', value: 'LOCKED' },
];

// UC18 Quản lý tài khoản: tìm kiếm, lọc theo trạng thái, xem chi tiết, khóa (bắt buộc lý do) và mở khóa.
export default function AdminAccountsPage() {
  const [items, setItems] = useState<AdminAccount[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(1);
  const [status, setStatus] = useState<AccountStatus | 'ALL'>('ALL');
  const [keyword, setKeyword] = useState('');
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [lockTarget, setLockTarget] = useState<AdminAccount | null>(null);
  const [details, setDetails] = useState<AdminAccountDetails | null>(null);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [form] = Form.useForm<{ reason: string }>();

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await adminAccountService.list({
        query: query.trim() || undefined,
        status: status === 'ALL' ? undefined : status,
        page,
        size: PAGE_SIZE,
      });
      setItems(result.items);
      setTotal(result.totalItems);
    } catch (e) {
      setError(readAccountError(e));
    } finally {
      setLoading(false);
    }
  }, [query, status, page]);

  useEffect(() => {
    void load();
  }, [load]);

  const openDetails = async (account: AdminAccount) => {
    setDetailsLoading(true);
    setDetails({ ...account, phone: '', avatarUrl: null, lockReason: null, buyingOrderCount: 0, sellingOrderCount: 0, productCount: 0, reportCount: 0 });
    try {
      setDetails(await adminAccountService.details(account.id));
    } catch (e) {
      setDetails(null);
      message.error(readAccountError(e));
    } finally {
      setDetailsLoading(false);
    }
  };

  const submitLock = async () => {
    if (!lockTarget) return;
    const { reason } = await form.validateFields();
    setBusyId(lockTarget.id);
    try {
      await adminAccountService.lock(lockTarget.id, reason.trim());
      message.success('Đã khóa tài khoản.');
      setLockTarget(null);
      form.resetFields();
      await load();
    } catch (e) {
      message.error(readAccountError(e));
    } finally {
      setBusyId(null);
    }
  };

  const unlock = async (account: AdminAccount) => {
    setBusyId(account.id);
    try {
      await adminAccountService.unlock(account.id);
      message.success('Đã mở khóa tài khoản.');
      await load();
    } catch (e) {
      message.error(readAccountError(e));
    } finally {
      setBusyId(null);
    }
  };

  const columns: ColumnsType<AdminAccount> = [
    { title: 'ID', dataIndex: 'id', width: 70 },
    { title: 'Họ tên', dataIndex: 'fullName' },
    { title: 'Email', dataIndex: 'email' },
    {
      title: 'Vai trò',
      dataIndex: 'role',
      width: 100,
      render: (role: AdminAccount['role']) => <Tag color={role === 'ADMIN' ? 'geekblue' : 'default'}>{role === 'ADMIN' ? 'Admin' : 'Người dùng'}</Tag>,
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      width: 140,
      render: (s: AccountStatus) => <Tag color={s === 'ACTIVE' ? 'green' : 'red'}>{s === 'ACTIVE' ? 'Đang hoạt động' : 'Đã khóa'}</Tag>,
    },
    {
      title: 'Thao tác',
      width: 220,
      render: (_, account) => (
        <Space>
          <Button size="small" onClick={() => void openDetails(account)}>Chi tiết</Button>
          {account.role === 'ADMIN' ? null : account.status === 'ACTIVE' ? (
            <Button size="small" danger loading={busyId === account.id} onClick={() => { form.resetFields(); setLockTarget(account); }}>Khóa</Button>
          ) : (
            <Popconfirm title="Mở khóa tài khoản này?" okText="Mở khóa" cancelText="Hủy" onConfirm={() => unlock(account)}>
              <Button size="small" loading={busyId === account.id}>Mở khóa</Button>
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <Typography.Title level={3} style={{ margin: 0 }}>Quản lý tài khoản</Typography.Title>
        <Typography.Text type="secondary">UC18 · Tìm kiếm, khóa hoặc mở khóa tài khoản. Khóa tài khoản sẽ hủy các đơn đang xử lý và ẩn sản phẩm của họ.</Typography.Text>
      </div>
      <Space wrap>
        <Input.Search
          allowClear
          placeholder="Tìm theo họ tên hoặc email"
          prefix={<SearchOutlined />}
          style={{ width: 320 }}
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
          onSearch={(value) => { setPage(1); setQuery(value); }}
        />
        <Segmented
          options={statusFilters}
          value={status}
          onChange={(value) => { setPage(1); setStatus(value as AccountStatus | 'ALL'); }}
        />
      </Space>
      {error ? <Alert type="error" showIcon message={error} action={<Button size="small" onClick={() => void load()}>Thử lại</Button>} /> : null}
      <Table<AdminAccount>
        rowKey="id"
        loading={loading}
        columns={columns}
        dataSource={items}
        locale={{ emptyText: 'Không có tài khoản phù hợp.' }}
        pagination={{ current: page, pageSize: PAGE_SIZE, total, showSizeChanger: false, onChange: setPage }}
        scroll={{ x: 'max-content' }}
      />
      <Modal
        open={!!lockTarget}
        title={`Khóa tài khoản ${lockTarget?.fullName ?? ''}`}
        okText="Khóa tài khoản"
        okButtonProps={{ danger: true }}
        cancelText="Hủy"
        confirmLoading={busyId !== null && busyId === lockTarget?.id}
        onOk={() => void submitLock()}
        onCancel={() => setLockTarget(null)}
        destroyOnHidden
      >
        <Form form={form} layout="vertical">
          <Form.Item
            name="reason"
            label="Lý do khóa"
            rules={[
              { required: true, whitespace: true, message: 'Vui lòng nhập lý do khóa.' },
              { max: 500, message: 'Lý do tối đa 500 ký tự.' },
            ]}
          >
            <Input.TextArea rows={4} maxLength={500} showCount placeholder="Ví dụ: Có nhiều báo cáo lừa đảo đã được xác minh" />
          </Form.Item>
        </Form>
      </Modal>
      <Modal open={!!details} title="Chi tiết tài khoản" footer={null} onCancel={() => setDetails(null)} destroyOnHidden>
        {details ? (
          <Descriptions bordered size="small" column={1} className={detailsLoading ? 'opacity-60' : ''}>
            <Descriptions.Item label="Họ tên">{details.fullName}</Descriptions.Item>
            <Descriptions.Item label="Email">{details.email}</Descriptions.Item>
            <Descriptions.Item label="Số điện thoại">{details.phone || '—'}</Descriptions.Item>
            <Descriptions.Item label="Trạng thái">{details.status === 'ACTIVE' ? 'Đang hoạt động' : 'Đã khóa'}</Descriptions.Item>
            {details.status === 'LOCKED' ? <Descriptions.Item label="Lý do khóa">{details.lockReason || '—'}</Descriptions.Item> : null}
            <Descriptions.Item label="Đơn đã mua">{details.buyingOrderCount}</Descriptions.Item>
            <Descriptions.Item label="Đơn đã bán">{details.sellingOrderCount}</Descriptions.Item>
            <Descriptions.Item label="Sản phẩm">{details.productCount}</Descriptions.Item>
            <Descriptions.Item label="Báo cáo liên quan">{details.reportCount}</Descriptions.Item>
          </Descriptions>
        ) : null}
      </Modal>
    </div>
  );
}
