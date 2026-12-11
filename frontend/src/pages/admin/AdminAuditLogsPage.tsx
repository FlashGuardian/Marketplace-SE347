import { useEffect, useState } from 'react';
import {
  Alert,
  Button,
  DatePicker,
  Form,
  Input,
  InputNumber,
  Select,
  Space,
  Table,
  Tag,
  Typography,
} from 'antd';
import type { TableProps } from 'antd';
import dayjs, { type Dayjs } from 'dayjs';
import {
  auditLogService,
  readAuditLogApiError,
  type AuditLogItem,
  type AuditLogQuery,
  type AuditSortDirection,
  type AuditSortField,
  type AuditTargetType,
} from '../../services/auditLogService';

interface FilterValues {
  query?: string;
  adminId?: number;
  targetType?: AuditTargetType;
  targetId?: number;
  dateRange?: [Dayjs | null, Dayjs | null] | null;
}

const targetLabels: Record<AuditTargetType, string> = {
  USER: 'Tài khoản',
  CATEGORY: 'Danh mục',
  PRODUCT: 'Sản phẩm',
  REPORT: 'Báo cáo',
  ORDER: 'Đơn hàng',
};

const actionLabels: Record<string, string> = {
  LOCK_USER: 'Khóa tài khoản',
  UNLOCK_USER: 'Mở khóa tài khoản',
  CREATE_CATEGORY: 'Tạo danh mục',
  UPDATE_CATEGORY: 'Cập nhật danh mục',
  TOGGLE_CATEGORY: 'Đổi trạng thái danh mục',
  DELETE_CATEGORY: 'Xóa danh mục',
  HIDE_PRODUCT: 'Ẩn sản phẩm',
  REMOVE_PRODUCT: 'Gỡ sản phẩm',
  HANDLE_REPORT: 'Xử lý báo cáo',
  VIEW_ORDER: 'Xem đơn hàng',
};

const targetOptions = Object.entries(targetLabels).map(([value, label]) => ({ value, label }));

export default function AdminAuditLogsPage() {
  const [form] = Form.useForm<FilterValues>();
  const [logs, setLogs] = useState<AuditLogItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(20);
  const [totalItems, setTotalItems] = useState(0);
  const [reloadKey, setReloadKey] = useState(0);
  const [filters, setFilters] = useState<Omit<AuditLogQuery, 'page' | 'size'>>({});
  const [sortBy, setSortBy] = useState<AuditSortField>('createdAt');
  const [sortDirection, setSortDirection] = useState<AuditSortDirection>('DESC');

  useEffect(() => {
    let active = true;
    setLoading(true);
    setLoadError(null);
    void auditLogService.list({ ...filters, page, size, sortBy, sortDirection })
      .then((result) => {
        if (!active) return;
        setLogs(result.items);
        setTotalItems(result.totalItems);
      })
      .catch((error: unknown) => {
        if (active) setLoadError(readAuditLogApiError(error));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [filters, page, size, sortBy, sortDirection, reloadKey]);

  const applyFilters = (values: FilterValues) => {
    const [start, end] = values.dateRange ?? [];
    setFilters({
      query: values.query?.trim() || undefined,
      adminId: values.adminId,
      targetType: values.targetType,
      targetId: values.targetId,
      from: start?.format('YYYY-MM-DDTHH:mm:ss'),
      to: end?.format('YYYY-MM-DDTHH:mm:ss'),
    });
    setPage(1);
  };

  const clearFilters = () => {
    form.resetFields();
    setFilters({});
    setPage(1);
  };

  const onTableChange: TableProps<AuditLogItem>['onChange'] = (pagination, _filters, sorter) => {
    setPage(pagination.current ?? 1);
    setSize(pagination.pageSize ?? 20);
    const selected = Array.isArray(sorter) ? sorter[0] : sorter;
    const field = selected?.field;
    const order = selected?.order;
    const supportedFields: AuditSortField[] = ['createdAt', 'action', 'adminId', 'targetType', 'targetId'];
    if (order && typeof field === 'string' && supportedFields.includes(field as AuditSortField)) {
      setSortBy(field as AuditSortField);
      setSortDirection(order === 'ascend' ? 'ASC' : 'DESC');
    } else {
      setSortBy('createdAt');
      setSortDirection('DESC');
    }
  };

  const columns: TableProps<AuditLogItem>['columns'] = [
    {
      title: 'Thời gian',
      dataIndex: 'createdAt',
      key: 'createdAt',
      sorter: true,
      sortOrder: sortBy === 'createdAt' ? (sortDirection === 'ASC' ? 'ascend' : 'descend') : null,
      render: (value: string) => dayjs(value).format('DD/MM/YYYY HH:mm:ss'),
      width: 180,
    },
    {
      title: 'Quản trị viên',
      dataIndex: 'adminId',
      key: 'adminId',
      sorter: true,
      sortOrder: sortBy === 'adminId' ? (sortDirection === 'ASC' ? 'ascend' : 'descend') : null,
      width: 130,
    },
    {
      title: 'Thao tác',
      dataIndex: 'action',
      key: 'action',
      sorter: true,
      sortOrder: sortBy === 'action' ? (sortDirection === 'ASC' ? 'ascend' : 'descend') : null,
      render: (action: string) => <Tag color="blue">{actionLabels[action] ?? action}</Tag>,
      width: 190,
    },
    {
      title: 'Đối tượng',
      dataIndex: 'targetType',
      key: 'targetType',
      sorter: true,
      sortOrder: sortBy === 'targetType' ? (sortDirection === 'ASC' ? 'ascend' : 'descend') : null,
      render: (type: AuditTargetType) => targetLabels[type] ?? type,
      width: 140,
    },
    {
      title: 'ID đối tượng',
      dataIndex: 'targetId',
      key: 'targetId',
      sorter: true,
      sortOrder: sortBy === 'targetId' ? (sortDirection === 'ASC' ? 'ascend' : 'descend') : null,
      width: 120,
    },
    {
      title: 'Lý do / ghi chú',
      dataIndex: 'reason',
      key: 'reason',
      render: (reason: string | null) => reason || '—',
    },
  ];

  return (
    <Space direction="vertical" size="middle" style={{ width: '100%' }}>
      <div>
        <Typography.Title level={3} style={{ margin: 0 }}>Nhật ký quản trị</Typography.Title>
        <Typography.Text type="secondary">Tra cứu thao tác quản trị viên theo thời gian, người thực hiện và đối tượng.</Typography.Text>
      </div>

      <Form<FilterValues>
        form={form}
        layout="vertical"
        onFinish={applyFilters}
        initialValues={{ dateRange: null }}
      >
        <div className="grid grid-cols-1 gap-3 md:grid-cols-2 xl:grid-cols-3">
          <Form.Item label="Tìm trong thao tác / lý do" name="query">
            <Input allowClear maxLength={100} placeholder="Nhập từ khóa" />
          </Form.Item>
          <Form.Item label="Quản trị viên (ID)" name="adminId">
            <InputNumber min={1} precision={0} style={{ width: '100%' }} placeholder="ID quản trị viên" />
          </Form.Item>
          <Form.Item label="Loại đối tượng" name="targetType">
            <Select allowClear options={targetOptions} placeholder="Tất cả loại" />
          </Form.Item>
          <Form.Item label="ID đối tượng" name="targetId">
            <InputNumber min={1} precision={0} style={{ width: '100%' }} placeholder="ID đối tượng" />
          </Form.Item>
          <Form.Item label="Khoảng thời gian" name="dateRange">
            <DatePicker.RangePicker
              allowEmpty={[true, true]}
              showTime
              format="DD/MM/YYYY HH:mm"
              style={{ width: '100%' }}
              placeholder={['Từ ngày', 'Đến ngày']}
            />
          </Form.Item>
          <Form.Item label="Sắp xếp">
            <Select
              value={`${sortBy}:${sortDirection}`}
              options={[
                { value: 'createdAt:DESC', label: 'Mới nhất trước' },
                { value: 'createdAt:ASC', label: 'Cũ nhất trước' },
                { value: 'action:ASC', label: 'Thao tác A–Z' },
                { value: 'adminId:ASC', label: 'Quản trị viên tăng dần' },
                { value: 'targetType:ASC', label: 'Loại đối tượng A–Z' },
                { value: 'targetId:ASC', label: 'ID đối tượng tăng dần' },
              ]}
              onChange={(value: string) => {
                const [field, direction] = value.split(':') as [AuditSortField, AuditSortDirection];
                setSortBy(field);
                setSortDirection(direction);
                setPage(1);
              }}
            />
          </Form.Item>
        </div>
        <Space>
          <Button type="primary" htmlType="submit">Lọc nhật ký</Button>
          <Button onClick={clearFilters}>Xóa bộ lọc</Button>
        </Space>
      </Form>

      {loadError && (
        <Alert
          type="error"
          showIcon
          message={loadError}
          action={<Button size="small" onClick={() => setReloadKey((current) => current + 1)}>Thử lại</Button>}
        />
      )}

      <Table<AuditLogItem>
        rowKey="id"
        columns={columns}
        dataSource={logs}
        loading={loading}
        onChange={onTableChange}
        scroll={{ x: 900 }}
        locale={{ emptyText: 'Không có nhật ký phù hợp.' }}
        pagination={{
          current: page,
          pageSize: size,
          total: totalItems,
          showSizeChanger: true,
          pageSizeOptions: [10, 20, 50],
          showTotal: (total) => `Tổng ${total} bản ghi`,
        }}
      />
    </Space>
  );
}
