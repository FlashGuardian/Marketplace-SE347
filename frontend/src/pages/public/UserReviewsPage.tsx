import { useCallback, useEffect, useState } from 'react';
import { Alert, Button, Empty, List, Pagination, Rate, Skeleton, Typography } from 'antd';
import { useParams } from 'react-router-dom';
import { reviewService } from '../../services/reviewService';
import type { UserReviewsPage as ReviewsResult } from '../../services/reviewService';

const PAGE_SIZE = 10;
const formatDate = (iso: string) => new Intl.DateTimeFormat('vi-VN').format(new Date(iso));

// UC16.3 Đánh giá của một người dùng: điểm trung bình, số lượt đánh giá và danh sách, công khai.
export default function UserReviewsPage() {
  const { id } = useParams();
  const userId = Number(id);
  const [page, setPage] = useState(1);
  const [result, setResult] = useState<ReviewsResult | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<'notFound' | 'failed' | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setResult(await reviewService.forUser(userId, { page, size: PAGE_SIZE }));
    } catch (e) {
      setError((e as { status?: number })?.status === 404 ? 'notFound' : 'failed');
    } finally {
      setLoading(false);
    }
  }, [userId, page]);

  useEffect(() => {
    if (Number.isFinite(userId) && userId > 0) void load();
    else {
      setLoading(false);
      setError('notFound');
    }
  }, [load, userId]);

  return (
    <div className="mx-auto max-w-3xl space-y-4">
      <Typography.Title level={2} style={{ margin: 0 }}>Đánh giá từ cộng đồng</Typography.Title>

      {loading && <Skeleton active paragraph={{ rows: 4 }} />}
      {error === 'notFound' && <Empty description="Không tìm thấy người dùng này." />}
      {error === 'failed' && (
        <Alert type="error" showIcon message="Không tải được đánh giá." action={<Button size="small" onClick={() => void load()}>Thử lại</Button>} />
      )}

      {!loading && !error && result && (
        <>
          <div className="flex items-center gap-3 rounded-xl bg-slate-50 p-4">
            <span className="text-3xl font-bold">{result.ratingCount > 0 ? result.ratingAvg.toFixed(1).replace('.', ',') : '–'}</span>
            <div>
              <Rate disabled allowHalf value={result.ratingAvg} aria-label={`Điểm trung bình ${result.ratingAvg}`} />
              <div className="text-sm text-slate-500">{result.ratingCount} đánh giá</div>
            </div>
          </div>
          {result.items.length === 0 ? (
            <Empty description="Chưa có đánh giá nào." />
          ) : (
            <>
              <List
                bordered
                dataSource={result.items}
                renderItem={(item) => (
                  <List.Item>
                    <List.Item.Meta
                      title={<span>{item.reviewer.fullName} <Rate disabled value={item.rating} style={{ fontSize: 14 }} /></span>}
                      description={<>{item.comment ?? 'Không có nhận xét.'}<div className="text-xs text-slate-400">{formatDate(item.createdAt)}</div></>}
                    />
                  </List.Item>
                )}
              />
              {result.totalPages > 1 && (
                <div className="flex justify-center">
                  <Pagination current={result.page} pageSize={result.size} total={result.totalItems} showSizeChanger={false} onChange={setPage} />
                </div>
              )}
            </>
          )}
        </>
      )}
    </div>
  );
}
