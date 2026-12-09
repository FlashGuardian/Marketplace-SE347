import { useEffect, useState } from 'react';
import { Alert, Button, Empty, Spin, Tag, message } from 'antd';
import { FlagOutlined, MessageOutlined, PictureOutlined, ShoppingCartOutlined } from '@ant-design/icons';
import { useNavigate, useParams } from 'react-router-dom';
import { conditionLabel, formatPrice } from '../../components/common/productLabels';
import ReportProductModal from '../../components/report/ReportProductModal';
import { useAuth } from '../../contexts/useAuth';
import { cartService } from '../../services/cartService';
import { apiErrorMessage, productService, type ProductDetail } from '../../services/productService';

// UC05 Xem chi tiết sản phẩm. Sản phẩm Đang giữ vẫn xem được nhưng không thêm vào giỏ (QĐ-05).
export default function ProductDetailPage() {
  const { productId } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();
  const [product, setProduct] = useState<ProductDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [notFound, setNotFound] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [selected, setSelected] = useState(0);
  const [adding, setAdding] = useState(false);
  const [reporting, setReporting] = useState(false);

  useEffect(() => {
    const id = Number(productId);
    if (!Number.isInteger(id) || id <= 0) {
      setNotFound(true);
      setLoading(false);
      return;
    }
    setLoading(true);
    setNotFound(false);
    setError(null);
    setSelected(0);
    productService.detail(id)
      .then(setProduct)
      .catch((e) => (e?.response?.status === 404 ? setNotFound(true) : setError('Không tải được sản phẩm. Vui lòng thử lại.')))
      .finally(() => setLoading(false));
  }, [productId]);

  const openReport = () => {
    if (!user) {
      navigate('/login');
      return;
    }
    setReporting(true);
  };

  const addToCart = async () => {
    if (!product) return;
    if (!user) {
      navigate('/login');
      return;
    }
    setAdding(true);
    try {
      await cartService.addItem(product.id);
      message.success('Đã thêm vào giỏ hàng.');
    } catch (e) {
      message.error(apiErrorMessage(e, 'Không thể thêm vào giỏ hàng.'));
    } finally {
      setAdding(false);
    }
  };

  if (loading) return <div className="grid place-items-center py-20"><Spin size="large" /></div>;
  if (notFound) {
    return (
      <Empty description="Sản phẩm không tồn tại hoặc đã ngừng hiển thị." className="py-20">
        <Button type="primary" onClick={() => navigate('/')}>Về trang chủ</Button>
      </Empty>
    );
  }
  if (error || !product) return <Alert type="error" showIcon message={error ?? 'Đã có lỗi xảy ra.'} />;

  const held = product.status === 'HELD';
  const isOwner = user?.id === product.seller.id;
  const current = product.images[selected];

  return (
    <div className="grid gap-6 md:grid-cols-[minmax(0,440px)_1fr]">
      <div className="space-y-3">
        <div className="flex h-[440px] w-full items-center justify-center overflow-hidden rounded-xl bg-white text-6xl text-slate-300">
          {current ? <img src={current.url} alt={product.name} className="max-h-full max-w-full object-contain" /> : <PictureOutlined aria-label="Chưa có ảnh" />}
        </div>
        {product.images.length > 1 && (
          <div className="flex flex-wrap gap-2">
            {product.images.map((image, index) => (
              <button key={image.id} type="button" onClick={() => setSelected(index)} aria-label={`Ảnh ${index + 1}`}
                className={`h-16 w-16 overflow-hidden rounded-lg border-2 p-0 ${index === selected ? 'border-blue-500' : 'border-transparent'}`}>
                <img src={image.url} alt="" className="h-full w-full object-cover" />
              </button>
            ))}
          </div>
        )}
      </div>

      <div className="space-y-4">
        <div className="flex flex-wrap items-center gap-2">
          <Tag color="green" className="m-0">{conditionLabel(product.conditionLevel)}</Tag>
          {held ? <Tag color="orange" className="m-0">Đang giữ</Tag> : <Tag color="blue" className="m-0">Đang bán</Tag>}
          <Tag className="m-0">{product.category.name}</Tag>
        </div>
        <h1 className="m-0 text-2xl font-bold">{product.name}</h1>
        <div className="text-3xl font-bold text-blue-600">{formatPrice(product.price)}</div>
        <div className="text-sm text-slate-600">
          <div>Người bán: <strong>{product.seller.fullName}</strong></div>
          {product.pickupLocation && <div>Địa điểm giao nhận: {product.pickupLocation}</div>}
          <div>Đăng ngày: {new Date(product.createdAt).toLocaleDateString('vi-VN')}</div>
        </div>
        <div>
          <h2 className="m-0 mb-1 text-base font-semibold">Mô tả</h2>
          <p className="m-0 whitespace-pre-line">{product.description}</p>
        </div>
        {held && <Alert type="warning" showIcon message="Sản phẩm đang được giữ cho một đơn hàng khác." />}
        <div className="flex flex-wrap gap-2">
          <Button type="primary" size="large" icon={<ShoppingCartOutlined />} disabled={held || isOwner} loading={adding} onClick={addToCart}>
            {isOwner ? 'Sản phẩm của bạn' : 'Thêm vào giỏ'}
          </Button>
          <Button size="large" disabled={held || isOwner} onClick={() => navigate(`/checkout?productId=${product.id}`)}>Mua ngay</Button>
          <Button size="large" icon={<MessageOutlined />} disabled={isOwner} onClick={() => navigate('/chat')}>Chat người bán</Button>
          <Button size="large" icon={<FlagOutlined />} disabled={isOwner} onClick={openReport}>Báo cáo</Button>
        </div>
      </div>
      <ReportProductModal open={reporting} productId={product.id} productName={product.name} onClose={() => setReporting(false)} />
    </div>
  );
}
