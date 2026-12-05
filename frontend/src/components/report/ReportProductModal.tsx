import { useState } from 'react';
import { Form, Input, Modal, Select, Typography, message } from 'antd';
import { reportErrorMessage, reportReasonLabels, reportService } from '../../services/reportService';
import type { ReportReason } from '../../services/reportService';

interface FormValues {
  reason: ReportReason;
  description?: string;
}

interface Props {
  open: boolean;
  productId: number;
  productName: string;
  onClose: () => void;
}

// UC17 Hộp thoại "Báo cáo sản phẩm": chọn lý do (bắt buộc), nội dung bổ sung (không bắt buộc, tối đa 1000 ký tự).
export default function ReportProductModal({ open, productId, productName, onClose }: Props) {
  const [form] = Form.useForm<FormValues>();
  const [sending, setSending] = useState(false);

  const submit = async (values: FormValues) => {
    setSending(true);
    try {
      await reportService.create({
        targetType: 'PRODUCT',
        productId,
        reason: values.reason,
        description: values.description?.trim() || undefined,
      });
      message.success('Đã gửi báo cáo. Chúng tôi sẽ xem xét sớm nhất.');
      form.resetFields();
      onClose();
    } catch (error) {
      message.error(reportErrorMessage(error, 'Không gửi được báo cáo, vui lòng thử lại.'));
    } finally {
      setSending(false);
    }
  };

  return (
    <Modal
      title="Báo cáo sản phẩm"
      open={open}
      onCancel={onClose}
      onOk={() => form.submit()}
      okText="Gửi báo cáo"
      cancelText="Hủy bỏ"
      confirmLoading={sending}
      destroyOnHidden
      forceRender
    >
      <Typography.Paragraph>
        Sản phẩm: <Typography.Text strong>{productName}</Typography.Text>
      </Typography.Paragraph>
      <Form<FormValues> form={form} layout="vertical" onFinish={submit} preserve={false}>
        <Form.Item label="Lý do báo cáo" name="reason" rules={[{ required: true, message: 'Vui lòng chọn lý do báo cáo.' }]}>
          <Select
            placeholder="Chọn lý do"
            options={(Object.keys(reportReasonLabels) as ReportReason[]).map((value) => ({ value, label: reportReasonLabels[value] }))}
          />
        </Form.Item>
        <Form.Item label="Nội dung bổ sung" name="description" rules={[{ max: 1000, message: 'Nội dung bổ sung tối đa 1000 ký tự.' }]}>
          <Input.TextArea rows={4} placeholder="Mô tả thêm để chúng tôi có thể hỗ trợ..." showCount maxLength={1000} />
        </Form.Item>
      </Form>
    </Modal>
  );
}
