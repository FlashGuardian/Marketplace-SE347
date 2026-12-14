import { useCallback, useEffect, useState } from 'react';
import { Alert, Button, Empty, Input, Modal, Segmented, Space, Table, Tag, Typography, message } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { SearchOutlined } from '@ant-design/icons';
import { adminProductService, type AdminProduct, type AdminProductStatus } from '../../services/adminProductService';
import { formatPrice } from '../../components/common/productLabels';

const labels: Record<AdminProductStatus, { text: string; color: string }> = {
  SELLING: { text: 'Đang bán', color: 'blue' }, HELD: { text: 'Đang giữ', color: 'orange' },
  SOLD: { text: 'Đã bán', color: 'default' }, HIDDEN: { text: 'Đang ẩn', color: 'purple' }, REMOVED: { text: 'Đã gỡ', color: 'red' },
};
const filters = [
  { label: 'Tất cả', value: 'ALL' }, { label: 'Đang bán', value: 'SELLING' },
  { label: 'Đang giữ', value: 'HELD' }, { label: 'Đang ẩn', value: 'HIDDEN' },
  { label: 'Đã bán', value: 'SOLD' }, { label: 'Đã gỡ', value: 'REMOVED' },
];
export default function AdminProductsPage() {
  const [items, setItems] = useState<AdminProduct[]>([]);
  const [filter, setFilter] = useState<AdminProductStatus | 'ALL'>('ALL');
  const [keyword, setKeyword] = useState('');
  const [loading, setLoading] = useState(false);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [modal, setModal] = useState<{ item: AdminProduct; action: 'hide' | 'remove' } | null>(null);
  const [reason, setReason] = useState('');
  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try { setItems(await adminProductService.list(filter, keyword)); }
    catch (e) { setError((e as { message?: string })?.message ?? 'Không tải được danh sách sản phẩm.'); }
    finally { setLoading(false); }
  }, [filter, keyword]);
  useEffect(() => { void load(); }, [load]);
  const submitModeration = async () => {
    if (!modal || !reason.trim()) { message.warning('Vui lòng nhập lý do xử lý.'); return; }
    setBusyId(modal.item.id);
    try {
      if (modal.action === 'hide') await adminProductService.hide(modal.item.id, reason.trim());
      else await adminProductService.remove(modal.item.id, reason.trim());
      message.success(modal.action === 'hide' ? 'Đã ẩn sản phẩm.' : 'Đã gỡ sản phẩm.');
      setModal(null); setReason(''); await load();
    } catch (e) { message.error((e as { message?: string })?.message ?? 'Không thể xử lý sản phẩm.'); }
    finally { setBusyId(null); }
  };
  const columns: ColumnsType<AdminProduct> = [
    { title: 'Sản phẩm', key: 'product', render: (_, p) => <div className="flex min-w-56 items-center gap-3">
      <div className="grid h-14 w-14 shrink-0 place-items-center overflow-hidden rounded-lg bg-slate-100">{p.thumbnailUrl ? <img src={p.thumbnailUrl} alt="" className="h-full w-full object-cover" /> : 'Ảnh'}</div>
      <div className="min-w-0"><Typography.Text strong>{p.name}</Typography.Text><div className="text-xs text-slate-500">{p.categoryName} · #{p.id}</div>{p.violationReason && <div className="text-xs text-red-600">Lý do: {p.violationReason}</div>}</div>
    </div> },
    { title: 'Người bán', key: 'seller', render: (_, p) => <span>{p.sellerName} <span className="text-xs text-slate-400">(#{p.sellerId})</span></span> },
    { title: 'Giá', dataIndex: 'price', render: (v: number) => formatPrice(v) },
    { title: 'Trạng thái', dataIndex: 'status', render: (v: AdminProductStatus) => <Tag color={labels[v].color}>{labels[v].text}</Tag> },
    { title: 'Ngày đăng', dataIndex: 'createdAt', render: (v: string) => new Date(v).toLocaleDateString('vi-VN') },
    { title: 'Thao tác', key: 'action', render: (_, p) => <Space wrap>
      <Button size="small" disabled={p.status === 'HIDDEN' || p.status === 'REMOVED' || p.status === 'SOLD'} onClick={() => { setModal({ item: p, action: 'hide' }); setReason(''); }}>Ẩn</Button>
      <Button size="small" danger disabled={p.status === 'REMOVED'} onClick={() => { setModal({ item: p, action: 'remove' }); setReason(''); }}>Gỡ</Button>
    </Space> },
  ];
  return <div className="design-page admin-products-page">
    <div><h1 className="m-0 text-2xl font-bold">Kiểm duyệt sản phẩm</h1><p className="mt-1 text-sm text-slate-500">UC20 · Xem sản phẩm và ẩn hoặc gỡ nội dung vi phạm.</p></div>
    <div className="flex flex-wrap gap-2"><Input allowClear value={keyword} onChange={e => setKeyword(e.target.value)} onPressEnter={() => void load()} placeholder="Tìm theo tên sản phẩm hoặc người bán" prefix={<SearchOutlined />} className="max-w-md" /><Button onClick={() => void load()}>Tìm kiếm</Button></div>
    <div className="overflow-x-auto"><Segmented options={filters} value={filter} onChange={v => setFilter(v as AdminProductStatus | 'ALL')} /></div>
    {error && <Alert type="error" showIcon message={error} action={<Button size="small" onClick={() => void load()}>Tải lại</Button>} />}
    <Table<AdminProduct> rowKey="id" columns={columns} dataSource={items} loading={loading} scroll={{ x: 850 }} pagination={{ pageSize: 10 }} locale={{ emptyText: <Empty description="Không có sản phẩm phù hợp." /> }} />
    <Modal title={modal?.action === 'hide' ? 'Ẩn sản phẩm' : 'Gỡ sản phẩm'} open={!!modal} onCancel={() => setModal(null)} onOk={() => void submitModeration()} confirmLoading={busyId !== null} okText={modal?.action === 'hide' ? 'Xác nhận ẩn' : 'Xác nhận gỡ'} cancelText="Hủy">
      <p>Sản phẩm: <strong>{modal?.item.name}</strong></p><Input.TextArea rows={4} maxLength={500} showCount value={reason} onChange={e => setReason(e.target.value)} placeholder="Nhập lý do xử lý (bắt buộc)" />
    </Modal>
  </div>;
}
