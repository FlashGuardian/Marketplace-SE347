import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Button,
  Empty,
  Form,
  Input,
  Modal,
  Popconfirm,
  Rate,
  Segmented,
  Space,
  Table,
  Tabs,
  Tag,
  Typography,
  message,
} from 'antd';
import type { ColumnsType } from 'antd/es/table';
import dayjs from 'dayjs';
import type { MyOrder, OrderParty, OrderStatus } from '../../services/orderService';
import { orderService, readOrderError } from '../../services/orderService';
import { reviewErrorMessage, reviewService } from '../../services/reviewService';

type StatusFilter = OrderStatus | 'ALL';
type ReasonAction = { order: MyOrder; type: 'cancel' | 'reject' };

interface ReasonFormValues {
  reason: string;
}

interface ReviewFormValues {
  rating: number;
  comment?: string;
}

const statuses: { value: StatusFilter; label: string }[] = [
  { value: 'ALL', label: 'Tất cả' },
  { value: 'PENDING', label: 'Chờ xác nhận' },
  { value: 'CONFIRMED', label: 'Đã xác nhận' },
  { value: 'SHIPPING', label: 'Đang giao nhận' },
  { value: 'COMPLETED', label: 'Hoàn thành' },
  { value: 'REJECTED', label: 'Đã từ chối' },
  { value: 'CANCELLED', label: 'Đã hủy' },
];

const statusColors: Record<OrderStatus, string> = {
  PENDING: 'gold',
  CONFIRMED: 'blue',
  SHIPPING: 'processing',
  COMPLETED: 'green',
  REJECTED: 'red',
  CANCELLED: 'default',
};

function formatPrice(amount: number): string {
  return `${new Intl.NumberFormat('vi-VN').format(amount)}đ`;
}

function getPendingTime(expiresAt: string): string {
  const remainingHours = Math.max(0, Math.ceil(dayjs(expiresAt).diff(dayjs(), 'hour', true)));
  return remainingHours === 1 ? 'còn 1 giờ' : `còn ${remainingHours} giờ`;
}

function canReview(order: MyOrder): boolean {
  return order.status === 'COMPLETED'
    && (!order.completedAt || dayjs().isBefore(dayjs(order.completedAt).add(7, 'day')));
}

export default function MyOrdersPage() {
  const [party, setParty] = useState<OrderParty>('BUYER');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');
  const [orders, setOrders] = useState<MyOrder[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [reasonAction, setReasonAction] = useState<ReasonAction | null>(null);
  const [reasonDetails, setReasonDetails] = useState<{ title: string; reason: string } | null>(null);
  const [reviewOrder, setReviewOrder] = useState<MyOrder | null>(null);
  const [savingReason, setSavingReason] = useState(false);
  const [savingReview, setSavingReview] = useState(false);
  const [busyOrderId, setBusyOrderId] = useState<number | null>(null);
  const [reviewedOrderIds, setReviewedOrderIds] = useState<Set<number>>(() => new Set());
  const [reasonForm] = Form.useForm<ReasonFormValues>();
  const [reviewForm] = Form.useForm<ReviewFormValues>();

  const loadOrders = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      setOrders(await orderService.list(party));
    } catch (error) {
      setLoadError(readOrderError(error));
    } finally {
      setLoading(false);
    }
  }, [party]);

  useEffect(() => {
    void loadOrders();
  }, [loadOrders]);

  const visibleOrders = useMemo(
    () => statusFilter === 'ALL'
      ? orders
      : orders.filter((order) => order.status === statusFilter),
    [orders, statusFilter],
  );

  const runOrderAction = async (
    orderId: number,
    action: () => Promise<void>,
    successText: string,
  ) => {
    setBusyOrderId(orderId);
    try {
      await action();
      message.success(successText);
      await loadOrders();
    } catch (error) {
      message.error(readOrderError(error));
    } finally {
      setBusyOrderId(null);
    }
  };

  const openReasonDialog = (order: MyOrder, type: ReasonAction['type']) => {
    reasonForm.resetFields();
    setReasonAction({ order, type });
  };

  const submitReason = async (values: ReasonFormValues) => {
    if (!reasonAction) return;
    setSavingReason(true);
    try {
      if (reasonAction.type === 'cancel') {
        await orderService.cancel(reasonAction.order.orderId, values.reason.trim());
        message.success('Đã hủy đơn hàng.');
      } else {
        await orderService.reject(reasonAction.order.orderId, values.reason.trim());
        message.success('Đã từ chối đơn hàng.');
      }
      setReasonAction(null);
      await loadOrders();
    } catch (error) {
      message.error(readOrderError(error));
    } finally {
      setSavingReason(false);
    }
  };

  const openReviewDialog = async (order: MyOrder) => {
    try {
      const existingReview = await reviewService.mine(order.orderId);
      if (existingReview) {
        setReviewedOrderIds((current) => new Set(current).add(order.orderId));
        message.info(`Bạn đã đánh giá đơn này ${existingReview.rating}/5 sao.`);
        return;
      }
      reviewForm.resetFields();
      reviewForm.setFieldsValue({ rating: 5 });
      setReviewOrder(order);
    } catch (error) {
      message.error(reviewErrorMessage(error, 'Không kiểm tra được đánh giá.'));
    }
  };

  const submitReview = async (values: ReviewFormValues) => {
    if (!reviewOrder) return;
    setSavingReview(true);
    try {
      await reviewService.create(reviewOrder.orderId, {
        rating: values.rating,
        comment: values.comment?.trim() || undefined,
      });
      setReviewedOrderIds((current) => new Set(current).add(reviewOrder.orderId));
      setReviewOrder(null);
      message.success('Đã gửi đánh giá.');
    } catch (error) {
      message.error(reviewErrorMessage(error, 'Không gửi được đánh giá.'));
    } finally {
      setSavingReview(false);
    }
  };

  const showReason = (order: MyOrder) => {
    const reason = order.status === 'REJECTED' ? order.rejectReason : order.cancelReason;
    setReasonDetails({
      title: order.status === 'REJECTED' ? 'Lý do từ chối đơn' : 'Lý do hủy đơn',
      reason: reason || 'Không có lý do được ghi nhận.',
    });
  };

  const renderActions = (order: MyOrder) => {
    const actions = [];
    if (party === 'BUYER') {
      if (order.status === 'PENDING' || order.status === 'CONFIRMED') {
        actions.push(
          <Button
            key="cancel"
            size="small"
            danger
            onClick={() => openReasonDialog(order, 'cancel')}
          >
            Hủy đơn
          </Button>,
        );
      }
      if (order.status === 'SHIPPING') {
        actions.push(
          <Popconfirm
            key="received"
            title="Xác nhận đã nhận hàng?"
            description="Đơn hàng sẽ được chuyển sang trạng thái hoàn thành."
            okText="Đã nhận hàng"
            cancelText="Quay lại"
            onConfirm={() => void runOrderAction(
              order.orderId,
              () => orderService.markReceived(order.orderId),
              'Đã xác nhận nhận hàng.',
            )}
          >
            <Button size="small" type="primary" loading={busyOrderId === order.orderId}>
              Đã nhận hàng
            </Button>
          </Popconfirm>,
        );
      }
      if (canReview(order)) {
        actions.push(
          <Button
            key="review"
            size="small"
            disabled={reviewedOrderIds.has(order.orderId)}
            onClick={() => void openReviewDialog(order)}
          >
            {reviewedOrderIds.has(order.orderId) ? 'Đã đánh giá' : 'Đánh giá'}
          </Button>,
        );
      }
    } else {
      if (order.status === 'PENDING') {
        actions.push(
          <Popconfirm
            key="accept"
            title="Xác nhận đơn hàng này?"
            okText="Xác nhận"
            cancelText="Quay lại"
            onConfirm={() => void runOrderAction(
              order.orderId,
              () => orderService.accept(order.orderId),
              'Đã xác nhận đơn hàng.',
            )}
          >
            <Button size="small" type="primary" loading={busyOrderId === order.orderId}>
              Xác nhận
            </Button>
          </Popconfirm>,
          <Button
            key="reject"
            size="small"
            danger
            onClick={() => openReasonDialog(order, 'reject')}
          >
            Từ chối
          </Button>,
        );
      }
      if (order.status === 'CONFIRMED') {
        actions.push(
          <Popconfirm
            key="ship"
            title="Chuyển đơn sang đang giao nhận?"
            okText="Bắt đầu giao"
            cancelText="Quay lại"
            onConfirm={() => void runOrderAction(
              order.orderId,
              () => orderService.ship(order.orderId),
              'Đã cập nhật trạng thái giao nhận.',
            )}
          >
            <Button size="small" type="primary" loading={busyOrderId === order.orderId}>
              Bắt đầu giao
            </Button>
          </Popconfirm>,
        );
      }
      if (order.status === 'PENDING' || order.status === 'CONFIRMED') {
        actions.push(
          <Button
            key="cancel"
            size="small"
            danger
            onClick={() => openReasonDialog(order, 'cancel')}
          >
            Hủy đơn
          </Button>,
        );
      }
    }

    if (order.status === 'REJECTED' || order.status === 'CANCELLED') {
      actions.push(
        <Button key="reason" size="small" type="link" onClick={() => showReason(order)}>
          Xem lý do
        </Button>,
      );
    }
    return <Space size={[6, 6]} wrap>{actions}</Space>;
  };

  const columns: ColumnsType<MyOrder> = [
    {
      title: 'Mã đơn',
      dataIndex: 'orderCode',
      key: 'orderCode',
      width: 120,
    },
    {
      title: 'Sản phẩm',
      dataIndex: 'items',
      key: 'items',
      render: (items: MyOrder['items']) => (
        <div className="my-orders-products">
          {items.map((item) => <div key={item.productId}>{item.productName}</div>)}
        </div>
      ),
    },
    {
      title: 'Giá',
      dataIndex: 'totalAmount',
      key: 'totalAmount',
      width: 145,
      render: (amount: number) => formatPrice(amount),
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      key: 'status',
      width: 210,
      render: (_status: OrderStatus, order: MyOrder) => (
        <Space direction="vertical" size={2}>
          <Tag color={statusColors[order.status]}>{order.statusLabel}</Tag>
          {order.status === 'PENDING' && (
            <Typography.Text type="secondary" className="my-orders-expiry">
              {getPendingTime(order.expiresAt)}
            </Typography.Text>
          )}
        </Space>
      ),
    },
    {
      title: 'Thao tác',
      key: 'actions',
      width: 250,
      render: (_value: unknown, order: MyOrder) => renderActions(order),
    },
  ];

  return (
    <div className="my-orders-page">
      <div className="my-orders-heading">
        <Typography.Title level={3}>Đơn hàng của tôi</Typography.Title>
        <Typography.Paragraph>Theo dõi và cập nhật trạng thái các giao dịch của bạn.</Typography.Paragraph>
      </div>

      <Tabs
        activeKey={party}
        onChange={(key) => {
          setParty(key as OrderParty);
          setStatusFilter('ALL');
        }}
        items={[
          { key: 'BUYER', label: 'Đơn mua' },
          { key: 'SELLER', label: 'Đơn bán' },
        ]}
      />

      <Segmented
        className="my-orders-filters"
        value={statusFilter}
        options={statuses.map(({ value, label }) => ({ value, label }))}
        onChange={(value) => setStatusFilter(value as StatusFilter)}
      />

      {loadError && (
        <Alert
          className="my-orders-error"
          type="error"
          showIcon
          message={loadError}
          action={<Button size="small" onClick={() => void loadOrders()}>Thử lại</Button>}
        />
      )}

      <Table<MyOrder>
        className="my-orders-table"
        rowKey="orderId"
        columns={columns}
        dataSource={visibleOrders}
        loading={loading}
        locale={{ emptyText: <Empty description="Chưa có đơn hàng phù hợp." /> }}
        pagination={{ pageSize: 8, showSizeChanger: false, hideOnSinglePage: true }}
        scroll={{ x: 880 }}
      />

      {/* <Alert
        className="my-orders-note"
        type="info"
        showIcon
        message="Đơn chờ xác nhận sẽ tự hủy khi hết thời hạn. Người mua không thể hủy đơn đang giao nhận; hãy xác nhận đã nhận hàng để hoàn tất giao dịch."
      /> */}

      <Modal
        title={reasonDetails?.title}
        open={reasonDetails !== null}
        onCancel={() => setReasonDetails(null)}
        onOk={() => setReasonDetails(null)}
        okText="Đóng"
        cancelButtonProps={{ style: { display: 'none' } }}
        destroyOnHidden
      >
        <p>{reasonDetails?.reason}</p>
      </Modal>

      <Modal
        title={reasonAction?.type === 'reject' ? 'Từ chối đơn hàng' : 'Hủy đơn hàng'}
        open={reasonAction !== null}
        onCancel={() => setReasonAction(null)}
        onOk={() => reasonForm.submit()}
        okText={reasonAction?.type === 'reject' ? 'Từ chối đơn' : 'Hủy đơn'}
        cancelText="Quay lại"
        confirmLoading={savingReason}
        destroyOnHidden
      >
        <Form form={reasonForm} layout="vertical" onFinish={submitReason}>
          <Form.Item
            name="reason"
            label="Lý do"
            rules={[
              { required: true, whitespace: true, message: 'Vui lòng nhập lý do.' },
              { max: 500, message: 'Lý do tối đa 500 ký tự.' },
            ]}
          >
            <Input.TextArea rows={4} maxLength={500} showCount />
          </Form.Item>
        </Form>
      </Modal>

      <Modal
        title={`Đánh giá đơn ${reviewOrder?.orderCode ?? ''}`}
        open={reviewOrder !== null}
        onCancel={() => setReviewOrder(null)}
        onOk={() => reviewForm.submit()}
        okText="Gửi đánh giá"
        cancelText="Hủy"
        confirmLoading={savingReview}
        destroyOnHidden
      >
        <Form form={reviewForm} layout="vertical" onFinish={submitReview}>
          <Form.Item
            name="rating"
            label="Mức độ hài lòng"
            rules={[{ required: true, message: 'Vui lòng chọn số sao.' }]}
          >
            <Rate />
          </Form.Item>
          <Form.Item
            name="comment"
            label="Nhận xét (không bắt buộc)"
            rules={[{ max: 500, message: 'Nhận xét tối đa 500 ký tự.' }]}
          >
            <Input.TextArea rows={4} maxLength={500} showCount />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
}
