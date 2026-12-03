import { useCallback, useEffect, useState } from 'react';
import { Badge, Button, Empty, List, Popover, Spin, Typography } from 'antd';
import { BellOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import { notificationService, notificationTarget } from '../../services/notificationService';
import type { NotificationItem } from '../../services/notificationService';
import { timeAgo } from './timeAgo';

const POLL_MS = 10000; // Quyết định v1.1: không dùng WebSocket, tự lấy dữ liệu mới mỗi 5 đến 10 giây.
const PREVIEW = 5;

// Chuông thông báo trên thanh đầu trang: số chưa đọc, danh sách nhanh, đánh dấu đã đọc.
export default function NotificationBell() {
  const navigate = useNavigate();
  const [count, setCount] = useState(0);
  const [open, setOpen] = useState(false);
  const [items, setItems] = useState<NotificationItem[]>([]);
  const [loading, setLoading] = useState(false);

  const refreshCount = useCallback(async () => {
    try {
      setCount(await notificationService.unreadCount());
    } catch {
      // Lỗi mạng tạm thời: giữ số cũ, lần sau thử lại.
    }
  }, []);

  useEffect(() => {
    void refreshCount();
    const timer = window.setInterval(() => void refreshCount(), POLL_MS);
    return () => window.clearInterval(timer);
  }, [refreshCount]);

  const loadPreview = async () => {
    setLoading(true);
    try {
      setItems((await notificationService.list({ page: 1, size: PREVIEW })).items);
    } catch {
      setItems([]);
    } finally {
      setLoading(false);
    }
  };

  const onOpenChange = (next: boolean) => {
    setOpen(next);
    if (next) {
      void loadPreview();
      void refreshCount();
    }
  };

  const openItem = async (item: NotificationItem) => {
    setOpen(false);
    if (!item.isRead) {
      try {
        await notificationService.markRead(item.id);
      } catch {
        // Không chặn việc mở trang đích.
      }
      void refreshCount();
    }
    const target = notificationTarget(item);
    if (target) navigate(target);
  };

  const markAll = async () => {
    try {
      await notificationService.markAllRead();
      setItems((current) => current.map((item) => ({ ...item, isRead: true })));
      setCount(0);
    } catch {
      // Giữ nguyên trạng thái, người dùng có thể thử lại.
    }
  };

  const content = (
    <div style={{ width: 360 }}>
      <div className="mb-2 flex items-center justify-between">
        <Typography.Text strong>Thông báo nhanh</Typography.Text>
        <Button type="link" size="small" disabled={count === 0} onClick={() => void markAll()}>Đánh dấu tất cả đã đọc</Button>
      </div>
      {loading ? (
        <div className="grid place-items-center py-6"><Spin /></div>
      ) : items.length === 0 ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Chưa có thông báo nào." />
      ) : (
        <List
          size="small"
          dataSource={items}
          renderItem={(item) => (
            <List.Item onClick={() => void openItem(item)} className="cursor-pointer" style={{ background: item.isRead ? undefined : '#eff6ff' }}>
              <List.Item.Meta
                title={<span className={item.isRead ? '' : 'font-semibold'}>{item.title}</span>}
                description={<>{item.content}<div className="text-xs text-slate-400">{timeAgo(item.createdAt)}</div></>}
              />
            </List.Item>
          )}
        />
      )}
      <div className="mt-2 text-center">
        <Button type="link" onClick={() => { setOpen(false); navigate('/notifications'); }}>Xem tất cả thông báo</Button>
      </div>
    </div>
  );

  return (
    <Popover content={content} trigger="click" placement="bottomRight" open={open} onOpenChange={onOpenChange}>
      <Badge count={count} size="small" overflowCount={99}>
        <Button type="text" icon={<BellOutlined />} aria-label={count > 0 ? `Thông báo, ${count} chưa đọc` : 'Thông báo'} />
      </Badge>
    </Popover>
  );
}
