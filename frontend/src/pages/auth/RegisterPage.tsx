import { useState } from 'react';
import { Button, Form, Input, message } from 'antd';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../contexts/useAuth';
import type { RegisterCredentials } from '../../types/auth';

interface RegisterFormValues extends RegisterCredentials {
  confirmPassword: string;
}

export default function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form] = Form.useForm<RegisterFormValues>();
  const [loading, setLoading] = useState(false);

  const onFinish = async ({ confirmPassword: _confirmPassword, ...credentials }: RegisterFormValues) => {
    setLoading(true);
    try {
      await register(credentials);
      message.success('Đăng ký thành công.');
      navigate('/', { replace: true });
    } catch (error) {
      const errorMessage = error instanceof Error ? error.message : 'Đăng ký thất bại.';
      if (errorMessage.includes('Email này')) {
        form.setFields([{ name: 'email', errors: [errorMessage] }]);
      } else if (errorMessage.includes('Số điện thoại này')) {
        form.setFields([{ name: 'phone', errors: [errorMessage] }]);
      } else {
        message.error(errorMessage);
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-wrap">
      <div className="auth-card">
        <div className="mb-7 text-center">
          <Link to="/" className="brand">Chợ 2hand</Link>
          <h1 className="mb-1 mt-5 text-2xl font-bold text-slate-800">Tạo tài khoản</h1>
          <p className="text-slate-500">Đăng ký để bắt đầu mua bán cùng cộng đồng sinh viên.</p>
        </div>
        <Form form={form} layout="vertical" size="large" onFinish={onFinish}>
          <Form.Item
            name="fullName"
            label="Họ và tên"
            rules={[
              { required: true, whitespace: true, message: 'Vui lòng nhập họ và tên.' },
              { max: 100, message: 'Họ và tên tối đa 100 ký tự.' },
            ]}
          >
            <Input autoComplete="name" placeholder="Nguyễn Văn A" />
          </Form.Item>
          <Form.Item
            name="email"
            label="Email"
            rules={[
              { required: true, message: 'Vui lòng nhập email.' },
              { type: 'email', message: 'Email không hợp lệ.' },
              { max: 150, message: 'Email tối đa 150 ký tự.' },
            ]}
          >
            <Input autoComplete="email" placeholder="name@example.com" />
          </Form.Item>
          <Form.Item
            name="phone"
            label="Số điện thoại"
            rules={[
              { required: true, message: 'Vui lòng nhập số điện thoại.' },
              { pattern: /^[0-9]{9,15}$/, message: 'Số điện thoại phải có từ 9 đến 15 chữ số.' },
            ]}
          >
            <Input autoComplete="tel" inputMode="numeric" placeholder="0987654321" />
          </Form.Item>
          <Form.Item
            name="password"
            label="Mật khẩu"
            rules={[
              { required: true, message: 'Vui lòng nhập mật khẩu.' },
              { min: 8, max: 72, message: 'Mật khẩu phải có từ 8 đến 72 ký tự.' },
            ]}
          >
            <Input.Password autoComplete="new-password" placeholder="Ít nhất 8 ký tự" />
          </Form.Item>
          <Form.Item
            name="confirmPassword"
            label="Xác nhận mật khẩu"
            dependencies={['password']}
            rules={[
              { required: true, message: 'Vui lòng xác nhận mật khẩu.' },
              ({ getFieldValue }) => ({
                validator(_, value: string | undefined) {
                  if (!value || getFieldValue('password') === value) return Promise.resolve();
                  return Promise.reject(new Error('Mật khẩu xác nhận không khớp.'));
                },
              }),
            ]}
          >
            <Input.Password autoComplete="new-password" placeholder="Nhập lại mật khẩu" />
          </Form.Item>
          <Button type="primary" htmlType="submit" block loading={loading}>
            Tạo tài khoản
          </Button>
        </Form>
        <p className="mb-0 mt-5 text-center text-sm text-slate-500">
          Đã có tài khoản? <Link className="text-blue-600" to="/login">Đăng nhập</Link>
        </p>
      </div>
    </div>
  );
}
