import { useEffect, useState } from 'react';
import { Button, Empty, Table, Tabs, Tag } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { useNavigate } from 'react-router-dom';
import { formatPrice } from '../../components/common/productLabels';
import { appRoutes } from '../../config/appRoutes';
import { apiErrorMessage } from '../../services/productService';
import { orderService } from '../../services/orderService';
import { orderStatusLabels, type OrderStatus, type PageResponse, type PurchaseSummary, type SellerPartSummary } from '../../types/order';

const PAGE_SIZE = 10;

function formatDate(value: string): string {
  return new Date(value).toLocaleString('vi-VN');
}

function useTabData<T>(fetchPage: (page: number) => Promise<PageResponse<T>>) {
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResponse<T> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    fetchPage(page)
      .then((result) => {
        if (!cancelled) setData(result);
      })
      .catch((loadError) => {
        if (!cancelled) setError(apiErrorMessage(loadError, 'Không tải được danh sách đơn hàng'));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [page, fetchPage]);

  return { page, setPage, data, loading, error };
}

function BuyerTab() {
  const navigate = useNavigate();
  const { page, setPage, data, loading, error } = useTabData<PurchaseSummary>(orderService.listPurchases);

  const columns: ColumnsType<PurchaseSummary> = [
    { title: 'Mã đơn', dataIndex: 'purchaseCode' },
    { title: 'Thời gian', dataIndex: 'createdAt', render: formatDate },
    { title: 'Số phần đơn', dataIndex: 'partCount' },
    { title: 'Tổng tiền', dataIndex: 'totalAmount', render: formatPrice },
    {
      title: 'Trạng thái',
      dataIndex: 'partStatuses',
      render: (statuses: OrderStatus[]) => statuses.map((status, index) => (
        <Tag key={index}>{orderStatusLabels[status]}</Tag>
      )),
    },
  ];

  return (
    <Table<PurchaseSummary>
      rowKey="id"
      loading={loading}
      columns={columns}
      dataSource={data?.items ?? []}
      locale={{
        emptyText: error ? error : (
          <Empty description="Bạn chưa có đơn mua nào">
            <Button type="primary" onClick={() => navigate(appRoutes.home)}>Khám phá sản phẩm</Button>
          </Empty>
        ),
      }}
      onRow={(record) => ({ onClick: () => navigate(`${appRoutes.orders}/purchases/${record.id}`) })}
      pagination={{ current: page, pageSize: PAGE_SIZE, total: data?.totalItems ?? 0, onChange: setPage }}
    />
  );
}

function SellerTab() {
  const navigate = useNavigate();
  const { page, setPage, data, loading, error } = useTabData<SellerPartSummary>(orderService.listSellerParts);

  const columns: ColumnsType<SellerPartSummary> = [
    { title: 'Mã đơn', dataIndex: 'orderCode' },
    { title: 'Người mua', dataIndex: 'buyerName' },
    {
      title: 'Sản phẩm',
      dataIndex: 'items',
      render: (items: SellerPartSummary['items']) => items.map((item) => item.productName).join(', '),
    },
    { title: 'Thời gian', dataIndex: 'createdAt', render: formatDate },
    { title: 'Tổng tiền', dataIndex: 'totalAmount', render: formatPrice },
    { title: 'Trạng thái', dataIndex: 'status', render: (status: OrderStatus) => orderStatusLabels[status] },
  ];

  return (
    <Table<SellerPartSummary>
      rowKey="id"
      loading={loading}
      columns={columns}
      dataSource={data?.items ?? []}
      locale={{
        emptyText: error ? error : (
          <Empty description="Chưa có đơn bán nào">
            <Button type="primary" onClick={() => navigate(appRoutes.sell)}>Đăng bán sản phẩm</Button>
          </Empty>
        ),
      }}
      onRow={(record) => ({ onClick: () => navigate(`${appRoutes.orders}/parts/${record.id}`) })}
      pagination={{ current: page, pageSize: PAGE_SIZE, total: data?.totalItems ?? 0, onChange: setPage }}
    />
  );
}

// UC11 Xem đơn của tôi: tab mua và tab bán.
export default function MyOrdersPage() {
  return (
    <div className="space-y-4">
      <h1 className="text-xl font-semibold">Đơn hàng của tôi</h1>
      <Tabs
        items={[
          { key: 'buyer', label: 'Đơn mua', children: <BuyerTab /> },
          { key: 'seller', label: 'Đơn bán', children: <SellerTab /> },
        ]}
      />
    </div>
  );
}
