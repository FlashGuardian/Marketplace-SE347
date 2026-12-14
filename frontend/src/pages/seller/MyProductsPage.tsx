import { useCallback, useEffect, useState } from 'react';
import { Alert, Button, Empty, Popconfirm, Segmented, Space, Table, Tag, Tooltip, message } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { PictureOutlined, PlusOutlined } from '@ant-design/icons';
import { Link, useNavigate } from 'react-router-dom';
import { conditionLabel, formatPrice } from '../../components/common/productLabels';
import { apiErrorMessage, myProductService, type MyProductItem, type ProductStatus } from '../../services/productService';

const STATUS_LABELS: Record<ProductStatus, { text: string; color: string }> = {
  SELLING: { text: 'Đang bán', color: 'blue' },
  HELD: { text: 'Đang giữ', color: 'orange' },
  SOLD: { text: 'Đã bán', color: 'default' },
  HIDDEN: { text: 'Đang ẩn', color: 'purple' },
  REMOVED: { text: 'Bị gỡ', color: 'red' },
};

const FILTERS: { label: string; value: ProductStatus | 'ALL' }[] = [
  { label: 'Tất cả', value: 'ALL' },
  { label: 'Đang bán', value: 'SELLING' },
  { label: 'Đang giữ', value: 'HELD' },
  { label: 'Đang ẩn', value: 'HIDDEN' },
  { label: 'Đã bán', value: 'SOLD' },
  { label: 'Bị gỡ', value: 'REMOVED' },
];

// UC08 Sản phẩm của tôi: xem toàn bộ sản phẩm của mình, ẩn / hiện lại và vào chỉnh sửa (UC07).
export default function MyProductsPage() {
  const navigate = useNavigate();
  const [filter, setFilter] = useState<ProductStatus | 'ALL'>('ALL');
  const [items, setItems] = useState<MyProductItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setItems(await myProductService.list(filter === 'ALL' ? undefined : filter));
    } catch (e) {
      setError(apiErrorMessage(e, 'Không tải được danh sách sản phẩm của bạn.'));
    } finally {
      setLoading(false);
    }
  }, [filter]);

  useEffect(() => {
    void load();
  }, [load]);

  const run = async (id: number, action: 'hide' | 'show') => {
    setBusyId(id);
    try {
      await (action === 'hide' ? myProductService.hide(id) : myProductService.show(id));
      message.success(action === 'hide' ? 'Đã ẩn sản phẩm.' : 'Sản phẩm đã được hiện lại.');
      await load();
    } catch (e) {
      message.error(apiErrorMessage(e, 'Không thể thực hiện thao tác.'));
    } finally {
      setBusyId(null);
    }
  };

  const hideTip = (item: MyProductItem) => {
    if (item.hasActiveOrder || item.status === 'HELD') return 'Sản phẩm đang có đơn hàng đang xử lý, không thể ẩn.';
    return 'Chỉ sản phẩm đang bán mới ẩn được.';
  };

  const columns: ColumnsType<MyProductItem> = [
    {
      title: 'Sản phẩm',
      key: 'product',
      render: (_, item) => (
        <div className="flex items-center gap-3">
          <div className="grid h-16 w-16 shrink-0 place-items-center overflow-hidden rounded-lg bg-white text-2xl text-slate-300">
            {item.thumbnailUrl ? <img src={item.thumbnailUrl} alt="" className="max-h-full max-w-full object-contain" /> : <PictureOutlined />}
          </div>
          <div className="min-w-0">
            <Link to={`/products/${item.id}`} className="font-semibold">{item.name}</Link>
            <div className="text-xs text-slate-500">{item.categoryName} · {conditionLabel(item.conditionLevel)}</div>
            {item.violationReason && <div className="text-xs text-red-600">Lý do: {item.violationReason}</div>}
          </div>
        </div>
      ),
    },
    { title: 'Giá', dataIndex: 'price', key: 'price', render: (value: number) => <strong className="text-blue-600">{formatPrice(value)}</strong> },
    {
      title: 'Trạng thái',
      key: 'status',
      render: (_, item) => {
        const label = STATUS_LABELS[item.status];
        const byAdmin = item.status === 'HIDDEN' && item.hiddenBy && item.hiddenBy !== 'SELLER';
        return (
          <Space direction="vertical" size={2}>
            <Tag color={label.color} className="m-0">{label.text}</Tag>
            {byAdmin && <span className="text-xs text-red-600">{item.hiddenBy === 'ADMIN' ? 'Bị quản trị viên ẩn' : 'Ẩn do tài khoản bị khóa'}</span>}
            {item.hasActiveOrder && <span className="text-xs text-orange-600">Có đơn đang xử lý</span>}
          </Space>
        );
      },
    },
    { title: 'Ngày đăng', dataIndex: 'createdAt', key: 'createdAt', render: (value: string) => new Date(value).toLocaleDateString('vi-VN') },
    {
      title: 'Thao tác',
      key: 'actions',
      render: (_, item) => (
        <Space wrap>
          <Button size="small" disabled={!item.canEdit} onClick={() => navigate(`/my-products/${item.id}/edit`)}>Chỉnh sửa</Button>
          {item.status === 'HIDDEN' ? (
            <Tooltip title={item.canShow ? '' : 'Sản phẩm bị ẩn bởi quản trị viên hoặc do tài khoản bị khóa, bạn không thể hiện lại.'}>
              <span>
                <Button size="small" type="primary" disabled={!item.canShow} loading={busyId === item.id} onClick={() => run(item.id, 'show')}>Hiện lại</Button>
              </span>
            </Tooltip>
          ) : (
            <Tooltip title={item.canHide ? '' : hideTip(item)}>
              <span>
                <Popconfirm title="Ẩn sản phẩm này?" description="Người mua sẽ không còn thấy sản phẩm cho đến khi bạn hiện lại."
                  okText="Ẩn" cancelText="Hủy" disabled={!item.canHide} onConfirm={() => run(item.id, 'hide')}>
                  <Button size="small" disabled={!item.canHide} loading={busyId === item.id}>Ẩn</Button>
                </Popconfirm>
              </span>
            </Tooltip>
          )}
        </Space>
      ),
    },
  ];

  return (
    <div className="design-page my-products-page">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="m-0 text-2xl font-bold">Sản phẩm của tôi</h1>
        <Button type="primary" icon={<PlusOutlined />} onClick={() => navigate('/sell')}>Đăng bán</Button>
      </div>
      <Segmented options={FILTERS} value={filter} onChange={(value) => setFilter(value as ProductStatus | 'ALL')} />
      {error && <Alert type="error" showIcon message={error} action={<Button size="small" onClick={() => void load()}>Thử lại</Button>} />}
      <Table<MyProductItem> rowKey="id" columns={columns} dataSource={items} loading={loading} pagination={{ pageSize: 10, hideOnSinglePage: true }}
        scroll={{ x: 'max-content' }}
        locale={{ emptyText: <Empty description={filter === 'ALL' ? 'Bạn chưa đăng sản phẩm nào.' : 'Không có sản phẩm ở trạng thái này.'} /> }} />
    </div>
  );
}
