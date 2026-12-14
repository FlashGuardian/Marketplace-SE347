import { useEffect, useState } from 'react';
import { Alert, Button, Form, Input, InputNumber, Select, Spin, Upload, message } from 'antd';
import type { UploadFile } from 'antd';
import { PlusOutlined } from '@ant-design/icons';
import { useNavigate, useParams } from 'react-router-dom';
import { catalogService, type CategoryOption } from '../../services/catalogService';
import { apiErrorMessage, myProductService, type MyProductDetail } from '../../services/productService';
import { conditionLabels } from '../../components/common/productLabels';

const MAX_IMAGES = 5;
const MAX_BYTES = 5 * 1024 * 1024;
const ACCEPTED = ['image/jpeg', 'image/png'];

interface EditForm {
  name: string;
  categoryId: number;
  price: number;
  conditionLevel: string;
  pickupLocation?: string;
  description: string;
}

// UC07 Chỉnh sửa sản phẩm. BR-08: khi sản phẩm đang có đơn, tên, mô tả, giá, danh mục và tình trạng bị khóa;
// vẫn sửa được địa điểm giao nhận và ảnh.
export default function EditProductPage() {
  const { productId } = useParams();
  const navigate = useNavigate();
  const [form] = Form.useForm<EditForm>();
  const [product, setProduct] = useState<MyProductDetail | null>(null);
  const [categories, setCategories] = useState<CategoryOption[]>([]);
  const [removed, setRemoved] = useState<number[]>([]);
  const [files, setFiles] = useState<UploadFile[]>([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const id = Number(productId);
    if (!Number.isInteger(id) || id <= 0) {
      setError('Sản phẩm không hợp lệ.');
      setLoading(false);
      return;
    }
    Promise.all([myProductService.detail(id), catalogService.categories()])
      .then(([detail, options]) => {
        setProduct(detail);
        // Danh mục hiện tại có thể đã ngừng hoạt động: vẫn hiển thị để giữ nguyên lựa chọn.
        setCategories(options.some((c) => c.id === detail.category.id) ? options : [...options, { id: detail.category.id, name: detail.category.name }]);
        form.setFieldsValue({
          name: detail.name,
          categoryId: detail.category.id,
          price: detail.price,
          conditionLevel: detail.conditionLevel,
          pickupLocation: detail.pickupLocation ?? undefined,
          description: detail.description,
        });
      })
      .catch((e) => setError(apiErrorMessage(e, 'Không tải được sản phẩm.')))
      .finally(() => setLoading(false));
  }, [productId, form]);

  if (loading) return <div className="grid place-items-center py-20"><Spin size="large" /></div>;
  if (!product) return <Alert type="error" showIcon message={error ?? 'Không tìm thấy sản phẩm.'} />;

  const kept = product.images.filter((image) => !removed.includes(image.id));
  const room = MAX_IMAGES - kept.length;
  const locked = product.coreLocked;

  const beforeUpload = (file: File) => {
    if (!ACCEPTED.includes(file.type)) {
      message.error(`"${file.name}" không phải ảnh JPG hoặc PNG.`);
      return Upload.LIST_IGNORE;
    }
    if (file.size > MAX_BYTES) {
      message.error(`"${file.name}" vượt quá 5 MB.`);
      return Upload.LIST_IGNORE;
    }
    return false;
  };

  const onFinish = async (values: EditForm) => {
    const newImages: File[] = [];
    files.forEach((f) => {
      if (f.originFileObj) newImages.push(f.originFileObj as File);
    });
    if (kept.length + newImages.length === 0) {
      setError('Sản phẩm cần có ít nhất 1 ảnh.');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await myProductService.update(product.id, { ...values, removeImageIds: removed, newImages });
      message.success('Đã lưu thay đổi.');
      navigate('/my-products');
    } catch (e) {
      setError(apiErrorMessage(e, 'Không thể lưu thay đổi. Vui lòng thử lại.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="design-page sell-page edit-product-page">
      <h1 className="m-0 text-2xl font-bold">Chỉnh sửa sản phẩm</h1>
      {locked && (
        <Alert type="warning" showIcon message="Sản phẩm đang có đơn hàng"
          description="Bạn không thể sửa tên, mô tả, giá, danh mục và tình trạng cho đến khi đơn được xử lý xong. Vẫn có thể đổi địa điểm giao nhận và ảnh." />
      )}
      {error && <Alert type="error" showIcon message={error} closable onClose={() => setError(null)} />}
      <Form form={form} layout="vertical" onFinish={onFinish} requiredMark>
        <Form.Item label="Tên sản phẩm" name="name" rules={[{ required: true, whitespace: true, message: 'Nhập tên sản phẩm' }, { max: 200 }]}>
          <Input maxLength={200} showCount disabled={locked} />
        </Form.Item>
        <Form.Item label="Danh mục" name="categoryId" rules={[{ required: true, message: 'Chọn danh mục' }]}>
          <Select disabled={locked} options={categories.map((c) => ({ value: c.id, label: c.name }))} />
        </Form.Item>
        <div className="grid gap-x-4 sm:grid-cols-2">
          <Form.Item label="Giá (đồng)" name="price" rules={[{ required: true, message: 'Nhập giá' }, { type: 'number', min: 1, message: 'Giá phải lớn hơn 0' }]}>
            <InputNumber<number> className="w-full" min={1} max={999999999999} step={1000} precision={0} disabled={locked}
              formatter={(v) => `${v ?? ''}`.replace(/\B(?=(\d{3})+(?!\d))/g, '.')} parser={(v) => Number((v ?? '').replace(/\./g, ''))} />
          </Form.Item>
          <Form.Item label="Tình trạng" name="conditionLevel" rules={[{ required: true }]}>
            <Select disabled={locked} options={Object.entries(conditionLabels).map(([value, label]) => ({ value, label }))} />
          </Form.Item>
        </div>
        <Form.Item label="Địa điểm giao nhận" name="pickupLocation" rules={[{ max: 255 }]}>
          <Input maxLength={255} />
        </Form.Item>
        <Form.Item label="Mô tả" name="description" rules={[{ required: true, whitespace: true, message: 'Nhập mô tả' }, { max: 2000 }]}>
          <Input.TextArea rows={5} maxLength={2000} showCount disabled={locked} />
        </Form.Item>

        <Form.Item label={`Ảnh sản phẩm (${kept.length + files.length}/${MAX_IMAGES}) · ảnh đầu tiên là ảnh đại diện`} required>
          <div className="flex flex-wrap gap-2">
            {kept.map((image) => (
              <div key={image.id} className="relative grid h-24 w-24 place-items-center overflow-hidden rounded-lg border border-slate-200 bg-white">
                <img src={image.url} alt="" className="max-h-full max-w-full object-contain" />
                <Button size="small" danger className="absolute bottom-1 right-1" onClick={() => setRemoved([...removed, image.id])}>Xóa</Button>
              </div>
            ))}
            <Upload listType="picture-card" multiple accept=".jpg,.jpeg,.png" fileList={files} beforeUpload={beforeUpload}
              onChange={({ fileList }) => setFiles(fileList.slice(0, Math.max(room, 0)))}>
              {files.length < room && <div><PlusOutlined /><div className="mt-2">Thêm ảnh</div></div>}
            </Upload>
          </div>
          {removed.length > 0 && (
            <Button type="link" size="small" onClick={() => setRemoved([])}>Hoàn tác xóa {removed.length} ảnh</Button>
          )}
        </Form.Item>

        <div className="flex gap-2">
          <Button onClick={() => navigate('/my-products')}>Hủy</Button>
          <Button type="primary" htmlType="submit" loading={submitting}>Lưu thay đổi</Button>
        </div>
      </Form>
    </div>
  );
}
