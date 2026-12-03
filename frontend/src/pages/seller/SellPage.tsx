import { useEffect, useState } from 'react';
import { Alert, Button, Form, Input, InputNumber, Select, Upload, message } from 'antd';
import type { UploadFile } from 'antd';
import { PlusOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import { catalogService, type CategoryOption } from '../../services/catalogService';
import { apiErrorMessage, productService } from '../../services/productService';
import { conditionLabels } from '../../components/common/productLabels';

const MAX_IMAGES = 5;
const MAX_BYTES = 5 * 1024 * 1024;
const ACCEPTED = ['image/jpeg', 'image/png'];

interface SellForm {
  name: string;
  categoryId: number;
  price: number;
  conditionLevel: string;
  pickupLocation?: string;
  description: string;
}

// UC06 Đăng bán sản phẩm: tối đa 5 ảnh JPG/PNG, mỗi ảnh tối đa 5 MB; ảnh đầu tiên là ảnh đại diện.
export default function SellPage() {
  const navigate = useNavigate();
  const [form] = Form.useForm<SellForm>();
  const [categories, setCategories] = useState<CategoryOption[]>([]);
  const [files, setFiles] = useState<UploadFile[]>([]);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    catalogService.categories().then(setCategories).catch(() => setError('Không tải được danh mục. Vui lòng tải lại trang.'));
  }, []);

  const beforeUpload = (file: File) => {
    if (!ACCEPTED.includes(file.type)) {
      message.error(`"${file.name}" không phải ảnh JPG hoặc PNG.`);
      return Upload.LIST_IGNORE;
    }
    if (file.size > MAX_BYTES) {
      message.error(`"${file.name}" vượt quá 5 MB.`);
      return Upload.LIST_IGNORE;
    }
    return false; // không tự upload, gửi cùng form khi bấm Đăng bán
  };

  const onFinish = async (values: SellForm) => {
    const images: File[] = [];
    files.forEach((f) => {
      if (f.originFileObj) images.push(f.originFileObj as File);
    });
    if (images.length === 0) {
      setError('Vui lòng chọn ít nhất 1 ảnh sản phẩm.');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const created = await productService.create({ ...values, images });
      message.success('Đăng bán thành công.');
      navigate(`/products/${created.id}`);
    } catch (e) {
      setError(apiErrorMessage(e, 'Không thể đăng bán. Vui lòng thử lại.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="mx-auto max-w-2xl space-y-4">
      <h1 className="m-0 text-2xl font-bold">Đăng bán sản phẩm</h1>
      {error && <Alert type="error" showIcon message={error} closable onClose={() => setError(null)} />}
      <Form form={form} layout="vertical" onFinish={onFinish} initialValues={{ conditionLevel: 'GOOD' }} requiredMark>
        <Form.Item label="Tên sản phẩm" name="name" rules={[{ required: true, whitespace: true, message: 'Nhập tên sản phẩm' }, { max: 200 }]}>
          <Input maxLength={200} showCount placeholder="Ví dụ: Giáo trình Giải tích 1" />
        </Form.Item>
        <Form.Item label="Danh mục" name="categoryId" rules={[{ required: true, message: 'Chọn danh mục' }]}>
          <Select placeholder="Chọn danh mục" options={categories.map((c) => ({ value: c.id, label: c.name }))} />
        </Form.Item>
        <div className="grid gap-x-4 sm:grid-cols-2">
          <Form.Item label="Giá (đồng)" name="price" rules={[{ required: true, message: 'Nhập giá' }, { type: 'number', min: 1, message: 'Giá phải lớn hơn 0' }]}>
            <InputNumber<number> className="w-full" min={1} max={999999999999} step={1000} precision={0}
              formatter={(v) => `${v ?? ''}`.replace(/\B(?=(\d{3})+(?!\d))/g, '.')} parser={(v) => Number((v ?? '').replace(/\./g, ''))} />
          </Form.Item>
          <Form.Item label="Tình trạng" name="conditionLevel" rules={[{ required: true }]}>
            <Select options={Object.entries(conditionLabels).map(([value, label]) => ({ value, label }))} />
          </Form.Item>
        </div>
        <Form.Item label="Địa điểm giao nhận" name="pickupLocation" rules={[{ max: 255 }]}>
          <Input placeholder="Ví dụ: KTX khu B, ĐHQG TP.HCM" maxLength={255} />
        </Form.Item>
        <Form.Item label="Mô tả" name="description" rules={[{ required: true, whitespace: true, message: 'Nhập mô tả' }, { max: 2000 }]}>
          <Input.TextArea rows={5} maxLength={2000} showCount placeholder="Tình trạng, thời gian sử dụng, lý do bán..." />
        </Form.Item>
        <Form.Item label={`Ảnh sản phẩm (${files.length}/${MAX_IMAGES}) · JPG/PNG, tối đa 5 MB mỗi ảnh · ảnh đầu tiên là ảnh đại diện`} required>
          <Upload listType="picture-card" multiple accept=".jpg,.jpeg,.png" fileList={files} beforeUpload={beforeUpload}
            onChange={({ fileList }) => setFiles(fileList.slice(0, MAX_IMAGES))}>
            {files.length < MAX_IMAGES && <div><PlusOutlined /><div className="mt-2">Thêm ảnh</div></div>}
          </Upload>
        </Form.Item>
        <Button type="primary" htmlType="submit" size="large" loading={submitting} block>Đăng bán</Button>
      </Form>
    </div>
  );
}
