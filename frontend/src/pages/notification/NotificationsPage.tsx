import { useCallback, useEffect, useState } from 'react';
import { Alert, Button, Empty, List, Pagination, Skeleton, Typography } from 'antd';
import { CheckCircleOutlined, ArrowRightOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import { timeAgo } from '../../components/common/timeAgo';
import { notificationService, notificationTarget } from '../../services/notificationService';
import type { NotificationItem, NotificationPage } from '../../services/notificationService';

const PAGE_SIZE = 10;

// Trang "Thông báo": cập nhật mới nhất về tin đăng và giao dịch; bấm một thông báo để đọc và mở nơi liên quan.
export default function NotificationsPage() {
  const navigate = useNavigate();
  const [page, setPage] = useState(1);
  const [result, setResult] = useState<NotificationPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(false);
    try {
      setResult(await notificationService.list({ page, size: PAGE_SIZE }));
    } catch {
      setError(true);
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    void load();
  }, [load]);

  const open = async (item: NotificationItem) => {
    if (!item.isRead) {
      try {
        await notificationService.markRead(item.id);
        setResult((current) => current && {
          ...current,
          items: current.items.map((entry) => (entry.id === item.id ? { ...entry, isRead: true } : entry)),
        });
      } catch {
        // Không chặn việc mở trang đích.
      }
    }
    const target = notificationTarget(item);
    if (target) navigate(target);
  };

  const markAll = async () => {
    try {
      await notificationService.markAllRead();
      await load();
    } catch {
      setError(true);
    }
  };

  const hasUnread = Boolean(result?.items.some((item) => !item.isRead));

  return (
    <div className="mx-auto max-w-3xl space-y-4">
      <div className="flex items-end justify-between gap-3">
        <div>
          <Typography.Title level={2} style={{ margin: 0 }}>Thông báo</Typography.Title>
          <Typography.Text type="secondary">Cập nhật mới nhất về tin đăng và giao dịch của bạn.</Typography.Text>
        </div>
        <Button onClick={() => void markAll()} disabled={!hasUnread}>Đánh dấu tất cả đã đọc</Button>
      </div>

      {error && (
        <Alert type="error" showIcon message="Không tải được thông báo." action={<Button size="small" onClick={() => void load()}>Thử lại</Button>} />
      )}
      {loading && !error && <Skeleton active paragraph={{ rows: 5 }} />}
      {!loading && !error && result && result.items.length === 0 && <Empty description="Chưa có thông báo nào." />}

      {!loading && !error && result && result.items.length > 0 && (
        <>
          <List
            bordered
            dataSource={result.items}
            renderItem={(item) => {
              const target = notificationTarget(item);
              return (
                <List.Item
                  onClick={() => void open(item)}
                  className="cursor-pointer"
                  style={{ background: item.isRead ? undefined : '#eff6ff' }}
                  extra={target ? <ArrowRightOutlined aria-label="Mở nội dung liên quan" /> : item.isRead ? <CheckCircleOutlined aria-label="Đã đọc" /> : null}
                >
                  <List.Item.Meta
                    title={<span className={item.isRead ? '' : 'font-semibold'}>{item.title}</span>}
                    description={<>{item.content}<div className="text-xs text-slate-400">{timeAgo(item.createdAt)}</div></>}
                  />
                </List.Item>
              );
            }}
          />
          {result.totalPages > 1 && (
            <div className="flex justify-center">
              <Pagination current={result.page} pageSize={result.size} total={result.totalItems} showSizeChanger={false} onChange={setPage} />
            </div>
          )}
        </>
      )}
    </div>
  );
}
