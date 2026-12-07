import { useState } from 'react';
import { Form, Input, Modal, Rate, Typography, message } from 'antd';
import { reviewErrorMessage, reviewService } from '../../services/reviewService';

interface Props {
  open: boolean;
  orderId: number;
  partnerName: string;
  productName: string;
  onClose: () => void;
  onSubmitted?: () => void;
}

const RATING_HINTS = ['Rất tệ', 'Tệ', 'Bình thường', 'Tốt', 'Rất tốt'];

// UC16 Hộp thoại "Đánh giá giao dịch": chọn 1 đến 5 sao (bắt buộc), nhận xét không bắt buộc (tối đa 500 ký tự).
// Chỉ mở cho đơn Hoàn thành trong vòng 7 ngày; backend kiểm lại và báo lỗi nếu quá hạn hoặc đã đánh giá.
export default function ReviewDialog({ open, orderId, partnerName, productName, onClose, onSubmitted }: Props) {
  const [form] = Form.useForm<{ rating: number; comment?: string }>();
  const [sending, setSending] = useState(false);

  const submit = async (values: { rating: number; comment?: string }) => {
    setSending(true);
    try {
      await reviewService.create(orderId, { rating: values.rating, comment: values.comment?.trim() || undefined });
      message.success('Cảm ơn bạn đã mua bán có trách nhiệm!');
      form.resetFields();
      onSubmitted?.();
      onClose();
    } catch (error) {
      message.error(reviewErrorMessage(error, 'Không gửi được đánh giá, vui lòng thử lại.'));
    } finally {
      setSending(false);
    }
  };

  return (
    <Modal
      title="Đánh giá giao dịch"
      open={open}
      onCancel={onClose}
      onOk={() => form.submit()}
      okText="Gửi đánh giá"
      cancelText="Để sau"
      confirmLoading={sending}
      destroyOnHidden
      forceRender
    >
      <Typography.Paragraph>
        Bạn thấy giao dịch với <Typography.Text strong>{partnerName}</Typography.Text> về{' '}
        <Typography.Text strong>{productName}</Typography.Text> thế nào?
      </Typography.Paragraph>
      <Form form={form} layout="vertical" onFinish={submit} preserve={false}>
        <Form.Item name="rating" label="Số sao" rules={[{ required: true, message: 'Vui lòng chọn số sao từ 1 đến 5.' }]}>
          <Rate tooltips={RATING_HINTS} />
        </Form.Item>
        <Form.Item name="comment" label="Nhận xét" rules={[{ max: 500, message: 'Nhận xét tối đa 500 ký tự.' }]}>
          <Input.TextArea rows={4} placeholder="Chia sẻ trải nghiệm mua bán của bạn..." showCount maxLength={500} />
        </Form.Item>
      </Form>
    </Modal>
  );
}
