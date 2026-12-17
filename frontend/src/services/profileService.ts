import apiClient from './apiClient';

export interface Profile {
  userId: number;
  fullName: string;
  email: string;
  phone: string;
  avatarUrl: string | null;
}

export interface ProfileInput {
  fullName: string;
  phone: string;
}

export interface ChangePasswordInput {
  currentPassword: string;
  newPassword: string;
}

export const profileService = {
  get: async (): Promise<Profile> => (await apiClient.get<Profile>('/users/me')).data,
  update: async (input: ProfileInput): Promise<Profile> =>
    (await apiClient.put<Profile>('/users/me', input)).data,
  uploadAvatar: async (file: File): Promise<Profile> => {
    const formData = new FormData();
    formData.append('file', file);
    return (await apiClient.put<Profile>('/users/me/avatar', formData)).data;
  },
  deleteAvatar: async (): Promise<Profile> =>
    (await apiClient.delete<Profile>('/users/me/avatar')).data,
  changePassword: async (input: ChangePasswordInput): Promise<void> => {
    await apiClient.post('/auth/change-password', input);
  },
};

export function readProfileError(error: unknown): { status?: number; message: string } {
  const value = error as {
    status?: number;
    message?: string;
    data?: { error?: string; message?: string };
    response?: { status?: number; data?: { error?: string; message?: string } };
  };
  const status = value?.status ?? value?.response?.status;
  const data = value?.data ?? value?.response?.data;
  if (status === undefined && !data) {
    return { message: 'Không kết nối được máy chủ. Vui lòng thử lại.' };
  }
  return {
    status,
    message: data?.message ?? data?.error ?? value?.message ?? 'Có lỗi xảy ra, vui lòng thử lại.',
  };
}
