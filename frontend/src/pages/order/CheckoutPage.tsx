import { useEffect, useRef, useState } from 'react';
import { Alert, Button, Empty, Form, Input, Radio, Spin, message } from 'antd';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { formatPrice } from '../../components/common/productLabels';
import { appRoutes } from '../../config/appRoutes';
import { cartService } from '../../services/cartService';
import { orderService } from '../../services/orderService';
import { apiErrorMessage, productService } from '../../services/productService';
import type { DeliveryMethod, PurchaseRequest } from '../../types/order';

interface CheckoutLine {
  productId: number;
  name: string;
  price: number;
}

interface FormValues {
  receiverName: string;
  receiverPhone: string;
  receiverAddress: string;
  deliveryMethod: DeliveryMethod;
  note?: string;
}

// UC10 Tạo đơn từ giỏ hàng hoặc "Mua ngay" (?productId=...).
export default function CheckoutPage() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const buyNowId = params.get('productId');
  const [lines, setLines] = useState<CheckoutLine[] | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [unavailableIds, setUnavailableIds] = useState<number[]>([]);
  const [form] = Form.useForm<FormValues>();
  // Reuse the key while the payload is unchanged so double clicks and retries do not create a second purchase.
  const keyRef = useRef<{ key: string; payload: string } | null>(null);

  useEffect(() => {
    let cancelled = false;
    async function load() {
      try {
        if (buyNowId) {
          const product = await productService.detail(Number(buyNowId));
          if (!cancelled) setLines([{ productId: product.id, name: product.name, price: product.price }]);
          return;
        }
        const cart = await cartService.getCart();
        const selected = cart.sellers
          .flatMap((seller) => seller.items)
          .filter((item) => item.selected && item.available)
          .map((item) => ({ productId: item.productId, name: item.name, price: item.price }));
        if (!cancelled) setLines(selected);
      } catch (loadError) {
        if (!cancelled) setError(apiErrorMessage(loadError, 'Không tải được thông tin đặt hàng'));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    load();
    return () => {
      cancelled = true;
    };
  }, [buyNowId]);

  const onFinish = async (values: FormValues) => {
    if (!lines || lines.length === 0) return;
    const body: PurchaseRequest = {
      source: buyNowId ? 'BUY_NOW' : 'CART',
      productIds: lines.map((line) => line.productId),
      receiverName: values.receiverName,
      receiverPhone: values.receiverPhone,
      receiverAddress: values.receiverAddress,
      deliveryMethod: values.deliveryMethod,
      note: values.note,
    };
    const payload = JSON.stringify(body);
    if (!keyRef.current || keyRef.current.payload !== payload) {
      keyRef.current = { key: crypto.randomUUID(), payload };
    }
    setSubmitting(true);
    setError(null);
    setUnavailableIds([]);
    try {
      const purchase = await orderService.createPurchase(body, keyRef.current.key);
      message.success('Đặt hàng thành công');
      navigate(`${appRoutes.orders}/purchases/${purchase.id}`);
    } catch (submitError) {
      const data = (submitError as { data?: { productIds?: number[] } }).data;
      if (data?.productIds) setUnavailableIds(data.productIds);
      setError(apiErrorMessage(submitError, 'Không thể đặt hàng, vui lòng thử lại'));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) return <div className="grid min-h-[50vh] place-items-center"><Spin size="large" /></div>;

  if (!lines || lines.length === 0) {
    return (
      <Empty description="Không có sản phẩm nào để đặt">
        <Link to={appRoutes.cart}>Quay lại giỏ hàng</Link>
      </Empty>
    );
  }

  const total = lines.reduce((sum, line) => sum + line.price, 0);

  return (
    <div className="mx-auto max-w-2xl space-y-4">
      <h1 className="text-xl font-semibold">Xác nhận đặt hàng</h1>
      <ul className="m-0 list-none space-y-1 p-0">
        {lines.map((line) => (
          <li key={line.productId} className="flex justify-between">
            <span>{line.name}</span>
            <span>{formatPrice(line.price)}</span>
          </li>
        ))}
      </ul>
      <div className="flex justify-between font-semibold">
        <span>Tổng tiền</span>
        <span>{formatPrice(total)}</span>
      </div>

      {error && <Alert type="error" showIcon message={error} />}
      {unavailableIds.length > 0 && (
        <Alert
          type="warning"
          showIcon
          message={`Các sản phẩm không còn sẵn sàng: ${lines
            .filter((line) => unavailableIds.includes(line.productId))
            .map((line) => line.name)
            .join(', ')}. Vui lòng bỏ các sản phẩm này và đặt lại.`}
        />
      )}

      <Form<FormValues>
        form={form}
        layout="vertical"
        onFinish={onFinish}
        initialValues={{ deliveryMethod: 'MEET' }}
      >
        <Form.Item name="receiverName" label="Người nhận" rules={[{ required: true, max: 100 }]}>
          <Input />
        </Form.Item>
        <Form.Item name="receiverPhone" label="Số điện thoại" rules={[{ required: true, max: 15 }]}>
          <Input />
        </Form.Item>
        <Form.Item name="receiverAddress" label="Địa chỉ hoặc điểm hẹn" rules={[{ required: true, max: 255 }]}>
          <Input />
        </Form.Item>
        <Form.Item name="deliveryMethod" label="Hình thức nhận hàng" rules={[{ required: true }]}>
          <Radio.Group>
            <Radio value="MEET">Gặp trực tiếp</Radio>
            <Radio value="SELLER_DELIVERS">Người bán giao</Radio>
          </Radio.Group>
        </Form.Item>
        <Form.Item name="note" label="Ghi chú" rules={[{ max: 500 }]}>
          <Input.TextArea rows={3} />
        </Form.Item>
        <Button type="primary" size="large" htmlType="submit" loading={submitting} block>
          Đặt hàng
        </Button>
      </Form>
    </div>
  );
}
