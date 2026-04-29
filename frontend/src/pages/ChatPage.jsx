import { useEffect, useState } from 'react';
import { useLocation } from 'react-router-dom';
import { Send } from 'lucide-react';
import Header from '../components/Header.jsx';
import { confirmChatAction, sendChatMessage } from '../api/lifecoach';

export default function ChatPage() {
  const location = useLocation();
  const [sessionId, setSessionId] = useState(null);
  const [messages, setMessages] = useState([]);
  const [pendingAction, setPendingAction] = useState(null);
  const [input, setInput] = useState(location.state?.prompt || '');

  useEffect(() => {
    if (location.state?.prompt) {
      setInput(location.state.prompt);
    }
  }, [location.state]);

  async function submit(event) {
    event.preventDefault();
    if (!input.trim()) return;
    const payload = { message: input };
    if (sessionId) {
      payload.session_id = sessionId;
    }
    const data = await sendChatMessage(payload);
    setSessionId(data.session.id);
    setMessages((current) => [...current, data.user_message, data.assistant_message]);
    setPendingAction(data.pending_action);
    setInput('');
  }

  async function resolve(confirmed) {
    const data = await confirmChatAction(pendingAction.id, confirmed);
    setMessages((current) => [...current, { id: `action-${data.id}`, role: 'assistant', content: data.result?.message || '요청이 처리됐어요.' }]);
    setPendingAction(null);
  }

  return (
    <section className="chat-screen">
      <Header title="코치" subtitle="채팅으로 일정과 운동을 관리할 수 있어요." />
      <div className="message-list">
        {messages.length === 0 && <p className="empty-text">계획, 고민, 일정 요청을 편하게 입력해 보세요.</p>}
        {messages.map((message) => (
          <div className={`bubble ${message.role}`} key={message.id}>{message.content}</div>
        ))}
        {pendingAction && (
          <div className="confirm-panel">
            <p>이 변경사항을 저장할까요?</p>
            <div>
              <button onClick={() => resolve(false)} type="button">아니요</button>
              <button onClick={() => resolve(true)} type="button">예</button>
            </div>
          </div>
        )}
      </div>
      <form className="chat-form" onSubmit={submit}>
        <input value={input} onChange={(e) => setInput(e.target.value)} placeholder="LifeCoach에게 메시지 보내기" />
        <button aria-label="메시지 보내기" type="submit"><Send size={18} /></button>
      </form>
    </section>
  );
}
