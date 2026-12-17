import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Avatar,
  Button,
  Form,
  Input,
  Modal,
  Spin,
  Typography,
  Upload,
  message,
} from 'antd';
import {
  CameraOutlined,
  DeleteOutlined,
  EditOutlined,
  LockOutlined,
  UserOutlined,
} from '@ant-design/icons';
import type { Profile, ProfileInput, ChangePasswordInput } from '../../services/profileService';
import { profileService, readProfileError } from '../../services/profileService';
import { useAuth } from '../../contexts/useAuth';

interface ProfileFormValues extends ProfileInput {}

interface PasswordFormValues extends ChangePasswordInput {
  confirmPassword: string;
}

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api';

function getAvatarSrc(avatarUrl: string | null): string | undefined {
  if (!avatarUrl) return undefined;
  return new URL(avatarUrl, new URL(API_BASE_URL, window.location.origin)).toString();
}

export default function ProfilePage() {
  const { updateDisplayName, logout } = useAuth();
  const [profile, setProfile] = useState<Profile | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [profileModalOpen, setProfileModalOpen] = useState(false);
  const [passwordModalOpen, setPasswordModalOpen] = useState(false);
  const [savingProfile, setSavingProfile] = useState(false);
  const [savingPassword, setSavingPassword] = useState(false);
  const [uploadingAvatar, setUploadingAvatar] = useState(false);
  const [deletingAvatar, setDeletingAvatar] = useState(false);
  const [profileForm] = Form.useForm<ProfileFormValues>();
  const [passwordForm] = Form.useForm<PasswordFormValues>();

  const loadProfile = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      setProfile(await profileService.get());
    } catch (error) {
      setLoadError(readProfileError(error).message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadProfile();
  }, [loadProfile]);

  const openProfileModal = () => {
    if (!profile) return;
    profileForm.setFieldsValue({ fullName: profile.fullName, phone: profile.phone });
    setProfileModalOpen(true);
  };

  const openPasswordModal = () => {
    passwordForm.resetFields();
    setPasswordModalOpen(true);
  };

  const saveProfile = async (values: ProfileFormValues) => {
    setSavingProfile(true);
    try {
      const updatedProfile = await profileService.update({
        fullName: values.fullName.trim(),
        phone: values.phone.trim(),
      });
      setProfile(updatedProfile);
      updateDisplayName(updatedProfile.fullName);
      setProfileModalOpen(false);
      message.success('Đã cập nhật thông tin cá nhân.');
    } catch (error) {
      const apiError = readProfileError(error);
      if (apiError.status === 409) {
        profileForm.setFields([{ name: 'phone', errors: ['Số điện thoại này đã được sử dụng.'] }]);
      } else {
        message.error(apiError.message);
      }
    } finally {
      setSavingProfile(false);
    }
  };

  const changePassword = async ({ confirmPassword: _confirmPassword, ...values }: PasswordFormValues) => {
    setSavingPassword(true);
    try {
      await profileService.changePassword(values);
      setPasswordModalOpen(false);
      message.success('Đổi mật khẩu thành công. Vui lòng đăng nhập lại.');
      logout();
    } catch (error) {
      const apiError = readProfileError(error);
      if (apiError.status === 401) {
        passwordForm.setFields([{ name: 'currentPassword', errors: ['Mật khẩu hiện tại không đúng.'] }]);
      } else if (apiError.message.includes('different from the current password')) {
        passwordForm.setFields([{ name: 'newPassword', errors: ['Mật khẩu mới phải khác mật khẩu hiện tại.'] }]);
      } else {
        message.error(apiError.message);
      }
    } finally {
      setSavingPassword(false);
    }
  };

  const uploadAvatar = async (file: File) => {
    if (!['image/jpeg', 'image/png'].includes(file.type)) {
      message.error('Chỉ chấp nhận ảnh JPG hoặc PNG.');
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      message.error('Ảnh đại diện tối đa 5 MB.');
      return;
    }

    setUploadingAvatar(true);
    try {
      setProfile(await profileService.uploadAvatar(file));
      message.success('Đã cập nhật ảnh đại diện.');
    } catch (error) {
      message.error(readProfileError(error).message);
    } finally {
      setUploadingAvatar(false);
    }
  };

  const deleteAvatar = async () => {
    setDeletingAvatar(true);
    try {
      setProfile(await profileService.deleteAvatar());
      message.success('Đã xóa ảnh đại diện.');
    } catch (error) {
      message.error(readProfileError(error).message);
    } finally {
      setDeletingAvatar(false);
    }
  };

  if (loading) {
    return <div className="profile-loading"><Spin size="large" /></div>;
  }

  if (!profile) {
    return (
      <div className="profile-page">
        <Alert
          type="error"
          showIcon
          message={loadError ?? 'Không tải được hồ sơ cá nhân.'}
          action={<Button size="small" onClick={() => void loadProfile()}>Thử lại</Button>}
        />
      </div>
    );
  }

  const avatarSrc = getAvatarSrc(profile.avatarUrl);

  return (
    <div className="profile-page">
      <div className="profile-heading">
        <Typography.Title level={3}>Hồ sơ cá nhân</Typography.Title>
        <Typography.Paragraph>Quản lý thông tin và bảo mật tài khoản của bạn.</Typography.Paragraph>
      </div>

      <div className="profile-layout">
        <section className="profile-card profile-identity">
          <Avatar size={112} src={avatarSrc} icon={<UserOutlined />} />
          <Typography.Title level={4}>{profile.fullName}</Typography.Title>
          <Typography.Text type="secondary">{profile.email}</Typography.Text>
          <div className="profile-avatar-actions">
            <Upload
              accept=".jpg,.jpeg,.png"
              showUploadList={false}
              beforeUpload={(file) => {
                void uploadAvatar(file);
                return Upload.LIST_IGNORE;
              }}
            >
              <Button icon={<CameraOutlined />} loading={uploadingAvatar} disabled={deletingAvatar}>
                Đổi ảnh
              </Button>
            </Upload>
            {profile.avatarUrl && (
              <Button
                icon={<DeleteOutlined />}
                danger
                loading={deletingAvatar}
                disabled={uploadingAvatar}
                onClick={() => void deleteAvatar()}
              >
                Xóa ảnh
              </Button>
            )}
          </div>
          <Typography.Text className="profile-avatar-hint">JPG hoặc PNG, tối đa 5 MB</Typography.Text>
        </section>

        <div className="profile-details">
          <section className="profile-card">
            <div className="profile-card-heading">
              <div>
                <Typography.Title level={4}>Thông tin cá nhân</Typography.Title>
                <Typography.Text type="secondary">Thông tin cơ bản của tài khoản</Typography.Text>
              </div>
              <Button type="primary" icon={<EditOutlined />} onClick={openProfileModal}>
                Chỉnh sửa thông tin
              </Button>
            </div>
            <dl className="profile-fields">
              <div><dt>Họ và tên</dt><dd>{profile.fullName}</dd></div>
              <div><dt>Email</dt><dd>{profile.email}<span className="profile-readonly">Không thể thay đổi</span></dd></div>
              <div><dt>Số điện thoại</dt><dd>{profile.phone}</dd></div>
            </dl>
          </section>

          <section className="profile-card profile-security">
            <div className="profile-card-heading">
              <div>
                <Typography.Title level={4}>Bảo mật</Typography.Title>
                <Typography.Text type="secondary">Định kỳ thay đổi mật khẩu để bảo vệ tài khoản.</Typography.Text>
              </div>
              <Button icon={<LockOutlined />} onClick={openPasswordModal}>Đổi mật khẩu</Button>
            </div>
          </section>
        </div>
      </div>

      <Modal
        title="Chỉnh sửa thông tin"
        open={profileModalOpen}
        onCancel={() => setProfileModalOpen(false)}
        onOk={() => profileForm.submit()}
        okText="Lưu thay đổi"
        cancelText="Hủy"
        confirmLoading={savingProfile}
        destroyOnHidden
      >
        <Form form={profileForm} layout="vertical" onFinish={saveProfile}>
          <Form.Item
            name="fullName"
            label="Họ và tên"
            rules={[
              { required: true, whitespace: true, message: 'Vui lòng nhập họ và tên.' },
              { max: 100, message: 'Họ và tên tối đa 100 ký tự.' },
            ]}
          >
            <Input autoComplete="name" maxLength={100} />
          </Form.Item>
          <Form.Item
            name="phone"
            label="Số điện thoại"
            rules={[
              { required: true, message: 'Vui lòng nhập số điện thoại.' },
              { pattern: /^[0-9]{9,15}$/, message: 'Số điện thoại phải có từ 9 đến 15 chữ số.' },
            ]}
          >
            <Input autoComplete="tel" inputMode="numeric" maxLength={15} />
          </Form.Item>
        </Form>
      </Modal>

      <Modal
        title="Đổi mật khẩu"
        open={passwordModalOpen}
        onCancel={() => setPasswordModalOpen(false)}
        onOk={() => passwordForm.submit()}
        okText="Đổi mật khẩu"
        cancelText="Hủy"
        confirmLoading={savingPassword}
        destroyOnHidden
      >
        <Form form={passwordForm} layout="vertical" onFinish={changePassword}>
          <Form.Item
            name="currentPassword"
            label="Mật khẩu hiện tại"
            rules={[{ required: true, message: 'Vui lòng nhập mật khẩu hiện tại.' }]}
          >
            <Input.Password autoComplete="current-password" />
          </Form.Item>
          <Form.Item
            name="newPassword"
            label="Mật khẩu mới"
            rules={[
              { required: true, message: 'Vui lòng nhập mật khẩu mới.' },
              { min: 8, max: 72, message: 'Mật khẩu phải có từ 8 đến 72 ký tự.' },
            ]}
          >
            <Input.Password autoComplete="new-password" />
          </Form.Item>
          <Form.Item
            name="confirmPassword"
            label="Nhập lại mật khẩu mới"
            dependencies={['newPassword']}
            rules={[
              { required: true, message: 'Vui lòng nhập lại mật khẩu mới.' },
              ({ getFieldValue }) => ({
                validator(_, value: string | undefined) {
                  if (!value || getFieldValue('newPassword') === value) return Promise.resolve();
                  return Promise.reject(new Error('Mật khẩu xác nhận không khớp.'));
                },
              }),
            ]}
          >
            <Input.Password autoComplete="new-password" />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
}
