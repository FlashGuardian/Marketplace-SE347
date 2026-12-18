import { useEffect, useState } from 'react';
import { Alert, Spin, Tag, Timeline } from 'antd';
import { useParams } from 'react-router-dom';
import { formatPrice } from '../../components/common/productLabels';
import { apiErrorMessage } from '../../services/productService';
import { orderService } from '../../services/orderService';
import {
  orderStatusLabels,
  type OrderItem,
  type OrderStatus,
  type OrderStatusHistory,
  type PurchaseResponse,
} from '../../types/order';

function formatDate(value: string): string {
  return new Date(value).toLocaleString('vi-VN');
}

function Items({ items }: { items: OrderItem[] }) {
  return (
    <ul className="m-0 list-none space-y-1 p-0">
      {items.map((item) => (
        <li key={item.productId} className="flex justify-between">
          <span>{item.productName}</span>
          <span>{formatPrice(item.unitPrice)}</span>
        </li>
      ))}
    </ul>
  );
}

function StatusTag({ status }: { status: OrderStatus }) {
  return <Tag color={status === 'COMPLETED' ? 'green' : status === 'PENDING' ? 'gold' : undefined}>{orderStatusLabels[status]}</Tag>;
}

function PurchaseDetail({ purchase }: { purchase: PurchaseResponse }) {
  return (
    <div className="space-y-4">
      <div className="flex justify-between">
        <span>Mã giao dịch: <strong>{purchase.purchaseCode}</strong></span>
        <span>{formatDate(purchase.createdAt)}</span>
      </div>
      {purchase.parts.map((part) => (
        <section key={part.id} className="rounded border border-slate-200 p-3">
          <div className="mb-2 flex justify-between">
            <span>{part.orderCode} · {part.sellerName}</span>
            <StatusTag status={part.status} />
          </div>
          <Items items={part.items} />
          <div className="mt-2 flex justify-between font-semibold">
            <span>Thành tiền</span>
            <span>{formatPrice(part.totalAmount)}</span>
          </div>
        </section>
      ))}
      <div className="flex justify-between text-lg font-semibold">
        <span>Tổng tiền</span>
        <span>{formatPrice(purchase.totalAmount)}</span>
      </div>
    </div>
  );
}

function PartDetail({ partId }: { partId: number }) {
  const [part, setPart] = useState<Awaited<ReturnType<typeof orderService.getPart>> | null>(null);
  const [history, setHistory] = useState<OrderStatusHistory[]>([]);

  useEffect(() => {
    let cancelled = false;
    Promise.all([orderService.getPart(partId), orderService.getPartHistory(partId)])
      .then(([detail, changes]) => {
        if (!cancelled) {
          setPart(detail);
          setHistory(changes);
        }
      })
      .catch(() => {
        if (!cancelled) setPart(null);
      });
    return () => {
      cancelled = true;
    };
  }, [partId]);

  if (!part) return <Alert type="error" showIcon message="Không tìm thấy đơn hàng hoặc bạn không có quyền xem" />;

  return (
    <div className="space-y-4">
      <div className="flex justify-between">
        <span>Mã đơn: <strong>{part.orderCode}</strong></span>
        <StatusTag status={part.status} />
      </div>
      <div className="grid grid-cols-1 gap-1 sm:grid-cols-2">
        <span>Người bán: {part.sellerName}</span>
        <span>Người mua: {part.buyerName}</span>
        <span>Thời gian: {formatDate(part.createdAt)}</span>
      </div>
      <Items items={part.items} />
      <div className="flex justify-between text-lg font-semibold">
        <span>Thành tiền</span>
        <span>{formatPrice(part.totalAmount)}</span>
      </div>
      <h2 className="text-base font-semibold">Lịch sử trạng thái</h2>
      <Timeline
        items={history.map((entry) => ({
          children: (
            <div>
              <div>{entry.fromStatus ? `${orderStatusLabels[entry.fromStatus]} → ` : ''}{orderStatusLabels[entry.toStatus]}</div>
              <div className="text-xs text-slate-500">
                {formatDate(entry.createdAt)} · {entry.changedBy === null ? 'Hệ thống' : 'Người dùng'}
                {entry.reason ? ` · ${entry.reason}` : ''}
              </div>
            </div>
          ),
        }))}
      />
    </div>
  );
}

// UC11 Chi tiết đơn: /my-orders/purchases/:purchaseId (người mua) hoặc /my-orders/parts/:partId (người bán).
export default function OrderDetailPage() {
  const { purchaseId, partId } = useParams();
  const [purchase, setPurchase] = useState<PurchaseResponse | null>(null);
  const [loading, setLoading] = useState(Boolean(purchaseId));
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!purchaseId) return;
    let cancelled = false;
    orderService.getPurchase(Number(purchaseId))
      .then((result) => {
        if (!cancelled) setPurchase(result);
      })
      .catch((loadError) => {
        if (!cancelled) setError(apiErrorMessage(loadError, 'Không tìm thấy đơn hàng hoặc bạn không có quyền xem'));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [purchaseId]);

  if (partId) {
    return (
      <div className="mx-auto max-w-2xl space-y-4">
        <h1 className="text-xl font-semibold">Chi tiết đơn</h1>
        <PartDetail partId={Number(partId)} />
      </div>
    );
  }

  if (loading) return <div className="grid min-h-[50vh] place-items-center"><Spin size="large" /></div>;
  if (error) return <Alert type="error" showIcon message={error} />;
  if (!purchase) return null;

  return (
    <div className="mx-auto max-w-2xl space-y-4">
      <h1 className="text-xl font-semibold">Chi tiết giao dịch</h1>
      <PurchaseDetail purchase={purchase} />
    </div>
  );
}
