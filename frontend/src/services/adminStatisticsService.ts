import apiClient from './apiClient';

export interface AdminStatistics {
  users: { total: number; active: number; locked: number };
  products: { total: number; selling: number; held: number; sold: number; hidden: number; removed: number };
  orders: {
    total: number; pending: number; confirmed: number; shipping: number; completed: number;
    rejected: number; cancelled: number; completedRevenue: number;
  };
  reports: { total: number; pending: number; resolved: number };
}

// UC22: số liệu tổng quan cho Admin.
export const adminStatisticsService = {
  get: async (): Promise<AdminStatistics> => (await apiClient.get<AdminStatistics>('/admin/statistics')).data,
};
