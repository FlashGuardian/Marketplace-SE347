import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Alert, Button, Empty, Input, List, Badge, Spin, Typography } from 'antd';
import { SendOutlined } from '@ant-design/icons';
import { chatService, readChatError, type ChatMessage, type ConversationItem, type MessageList } from '../../services/chatService';

const POLL_MS = 5000;
const formatTime = (value: string | null) =>
  value ? new Date(value).toLocaleString('vi-VN', { hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit' }) : '';

// UC15 Chat: danh sách cuộc trò chuyện bên trái, khung tin nhắn bên phải. Làm mới mỗi 5 giây.
export default function ChatPage() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const activeId = params.get('c') ? Number(params.get('c')) : null;
  const productId = params.get('product') ? Number(params.get('product')) : undefined;
  const [conversations, setConversations] = useState<ConversationItem[]>([]);
  const [thread, setThread] = useState<MessageList | null>(null);
  const [loadingList, setLoadingList] = useState(true);
  const [loadingThread, setLoadingThread] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [text, setText] = useState('');
  const [sending, setSending] = useState(false);
  const bottomRef = useRef<HTMLDivElement | null>(null);
  const attachProduct = useRef<number | undefined>(productId);

  const loadList = useCallback(async () => {
    try {
      setConversations(await chatService.conversations());
      setError(null);
    } catch (e) {
      setError(readChatError(e));
    } finally {
      setLoadingList(false);
    }
  }, []);

  const loadThread = useCallback(async (id: number, showSpinner: boolean) => {
    if (showSpinner) setLoadingThread(true);
    try {
      setThread(await chatService.messages(id));
      setError(null);
    } catch (e) {
      setThread(null);
      setError(readChatError(e));
    } finally {
      setLoadingThread(false);
    }
  }, []);

  useEffect(() => {
    void loadList();
    const timer = window.setInterval(() => void loadList(), POLL_MS);
    return () => window.clearInterval(timer);
  }, [loadList]);

  useEffect(() => {
    if (!activeId) {
      setThread(null);
      return undefined;
    }
    void loadThread(activeId, true);
    const timer = window.setInterval(() => void loadThread(activeId, false), POLL_MS);
    return () => window.clearInterval(timer);
  }, [activeId, loadThread]);

  const lastId = thread?.items.length ? thread.items[thread.items.length - 1].id : null;
  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [lastId, activeId]);

  const open = (id: number) => setParams({ c: String(id) });

  const send = async () => {
    const content = text.trim();
    if (!activeId || !content || sending) return;
    setSending(true);
    try {
      await chatService.send(activeId, content, attachProduct.current);
      attachProduct.current = undefined;
      setText('');
      await Promise.all([loadThread(activeId, false), loadList()]);
    } catch (e) {
      setError(readChatError(e));
    } finally {
      setSending(false);
    }
  };

  const renderMessage = (m: ChatMessage, index: number) => (
    <div key={m.id ?? `new-${index}`} className={`flex ${m.mine ? 'justify-end' : 'justify-start'}`}>
      <div
        className="max-w-[75%] rounded-2xl px-3 py-2"
        style={{ background: m.mine ? '#1677ff' : '#f0f2f5', color: m.mine ? '#fff' : 'inherit' }}
      >
        {m.productId ? (
          <button
            type="button"
            className="mb-1 block text-xs underline"
            style={{ color: 'inherit', background: 'none', border: 0, padding: 0, cursor: 'pointer' }}
            onClick={() => navigate(`/products/${m.productId}`)}
          >
            Về sản phẩm: {m.productName ?? `#${m.productId}`}
          </button>
        ) : null}
        <div className="whitespace-pre-wrap break-words">{m.content}</div>
        <div className="mt-1 text-right text-[11px]" style={{ opacity: 0.7 }}>{formatTime(m.createdAt)}</div>
      </div>
    </div>
  );

  return (
    <div className="design-page">
      <Typography.Title level={3}>Tin nhắn</Typography.Title>
      {error ? <Alert className="mb-3" type="error" showIcon message={error} closable onClose={() => setError(null)} /> : null}
      <div className="grid gap-4" style={{ gridTemplateColumns: 'minmax(220px, 300px) 1fr', minHeight: 480 }}>
        <div style={{ border: '1px solid #f0f0f0', borderRadius: 8, overflow: 'auto', maxHeight: 560 }}>
          <List
            loading={loadingList}
            dataSource={conversations}
            locale={{ emptyText: <Empty description="Chưa có cuộc trò chuyện nào. Mở một sản phẩm và chọn Chat với người bán." /> }}
            renderItem={(c) => (
              <List.Item
                onClick={() => open(c.id)}
                style={{ cursor: 'pointer', padding: '10px 14px', background: c.id === activeId ? '#e6f4ff' : undefined }}
              >
                <List.Item.Meta
                  title={<span className="flex items-center justify-between gap-2"><span>{c.otherUser.fullName}</span>{c.unreadCount > 0 ? <Badge count={c.unreadCount} /> : null}</span>}
                  description={<span className="block truncate">{c.lastMessage ?? 'Chưa có tin nhắn'}</span>}
                />
              </List.Item>
            )}
          />
        </div>
        <div className="flex flex-col" style={{ border: '1px solid #f0f0f0', borderRadius: 8, maxHeight: 560 }}>
          {!activeId ? (
            <div className="flex flex-1 items-center justify-center"><Empty description="Chọn một cuộc trò chuyện để bắt đầu." /></div>
          ) : (
            <>
              <div className="px-4 py-3 font-semibold" style={{ borderBottom: '1px solid #f0f0f0' }}>{thread?.otherUser.fullName ?? '...'}</div>
              <div className="flex flex-1 flex-col gap-2 overflow-auto px-4 py-3" style={{ minHeight: 320 }}>
                {loadingThread && !thread ? <Spin /> : null}
                {thread && thread.items.length === 0 ? <Empty description="Hãy gửi tin nhắn đầu tiên." /> : null}
                {thread?.items.map(renderMessage)}
                <div ref={bottomRef} />
              </div>
              <div className="flex gap-2 p-3" style={{ borderTop: '1px solid #f0f0f0' }}>
                <Input.TextArea
                  value={text}
                  autoSize={{ minRows: 1, maxRows: 4 }}
                  maxLength={1000}
                  placeholder="Nhập tin nhắn (Enter để gửi, Shift+Enter xuống dòng)"
                  onChange={(e) => setText(e.target.value)}
                  onPressEnter={(e) => { if (!e.shiftKey) { e.preventDefault(); void send(); } }}
                />
                <Button type="primary" icon={<SendOutlined />} loading={sending} disabled={!text.trim()} onClick={() => void send()}>Gửi</Button>
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
