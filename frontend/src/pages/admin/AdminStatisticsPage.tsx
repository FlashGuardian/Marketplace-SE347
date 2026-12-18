import { useCallback, useEffect, useState } from 'react';
import { Alert, Button, Col, Row, Spin, Typography } from 'antd';
import { BarChart, DonutChart } from '../../components/admin/StatsCharts';
import { adminStatisticsService, type AdminStatistics } from '../../services/adminStatisticsService';

// UC22 Thống kê: mỗi nhóm số liệu (người dùng, báo cáo, sản phẩm, đơn hàng) được thể hiện bằng một biểu đồ.
export default function AdminStatisticsPage() {
  const [data, setData] = useState<AdminStatistics | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await adminStatisticsService.get());
    } catch (e) {
      const err = e as { data?: { message?: string }; message?: string };
      setError(err?.data?.message ?? err?.message ?? 'Không tải được số liệu thống kê.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <div>
          <Typography.Title level={3} style={{ margin: 0 }}>Thống kê</Typography.Title>
          <Typography.Text type="secondary">UC22 · Số liệu tổng quan của hệ thống.</Typography.Text>
        </div>
        <Button onClick={() => void load()} loading={loading}>Làm mới</Button>
      </div>
      {error ? <Alert type="error" showIcon message={error} /> : null}
      {loading && !data ? <Spin /> : null}
      {data ? (
        <Row gutter={[16, 16]}>
          <Col xs={24} lg={12}>
            <DonutChart
              title="Người dùng"
              centerLabel="tài khoản"
              slices={[
                { label: 'Đang hoạt động', value: data.users.active, color: '#52c41a' },
                { label: 'Đã khóa', value: data.users.locked, color: '#f5222d' },
              ]}
            />
          </Col>
          <Col xs={24} lg={12}>
            <DonutChart
              title="Báo cáo vi phạm"
              centerLabel="báo cáo"
              slices={[
                { label: 'Chờ xử lý', value: data.reports.pending, color: '#faad14' },
                { label: 'Đã xử lý', value: data.reports.resolved, color: '#52c41a' },
              ]}
            />
          </Col>
          <Col xs={24} lg={12}>
            <BarChart
              title={`Sản phẩm (${data.products.total})`}
              slices={[
                { label: 'Đang bán', value: data.products.selling, color: '#1677ff' },
                { label: 'Đang giữ', value: data.products.held, color: '#faad14' },
                { label: 'Đã bán', value: data.products.sold, color: '#52c41a' },
                { label: 'Đang ẩn', value: data.products.hidden, color: '#8c8c8c' },
                { label: 'Bị gỡ', value: data.products.removed, color: '#f5222d' },
              ]}
            />
          </Col>
          <Col xs={24} lg={12}>
            <DonutChart
              title="Đơn hàng"
              centerLabel="đơn"
              slices={[
                { label: 'Chờ xác nhận', value: data.orders.pending, color: '#faad14' },
                { label: 'Đã xác nhận', value: data.orders.confirmed, color: '#1677ff' },
                { label: 'Đang giao', value: data.orders.shipping, color: '#13c2c2' },
                { label: 'Hoàn thành', value: data.orders.completed, color: '#52c41a' },
                { label: 'Bị từ chối', value: data.orders.rejected, color: '#ff7a45' },
                { label: 'Đã hủy', value: data.orders.cancelled, color: '#bfbfbf' },
              ]}
              footer={<>Doanh số đơn hoàn thành: <strong>{data.orders.completedRevenue.toLocaleString('vi-VN')} đ</strong></>}
            />
          </Col>
        </Row>
      ) : null}
    </div>
  );
}
