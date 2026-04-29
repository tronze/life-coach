import { useRef, useState } from 'react';
import { Check, X } from 'lucide-react';
import { formatScheduleTime, formatTodoStatus } from '../utils/schedules';

const SWIPE_THRESHOLD = 72;

export default function SwipeTodoItem({ todo, onOpen, onStatusChange }) {
  const startX = useRef(0);
  const dragged = useRef(false);
  const [offset, setOffset] = useState(0);

  function handlePointerDown(event) {
    startX.current = event.clientX;
    dragged.current = false;
    event.currentTarget.setPointerCapture?.(event.pointerId);
  }

  function handlePointerMove(event) {
    if (!startX.current) return;
    const delta = event.clientX - startX.current;
    if (Math.abs(delta) > 8) {
      dragged.current = true;
    }
    setOffset(Math.max(-96, Math.min(96, delta)));
  }

  async function handlePointerUp() {
    const finalOffset = offset;
    startX.current = 0;
    setOffset(0);
    if (finalOffset <= -SWIPE_THRESHOLD) {
      await onStatusChange(todo.id, 'done');
    }
    if (finalOffset >= SWIPE_THRESHOLD) {
      await onStatusChange(todo.id, 'canceled');
    }
  }

  function handleClick(event) {
    if (dragged.current) {
      event.preventDefault();
      event.stopPropagation();
      dragged.current = false;
      return;
    }
    onOpen(todo.id);
  }

  return (
    <div className={`swipe-shell status-${todo.todo_status}`}>
      <div className="swipe-action left cancel"><X size={18} />취소</div>
      <button
        className="schedule-row swipe-content"
        onClick={handleClick}
        onPointerDown={handlePointerDown}
        onPointerMove={handlePointerMove}
        onPointerUp={handlePointerUp}
        onPointerCancel={handlePointerUp}
        style={{ transform: `translateX(${offset}px)` }}
        type="button"
      >
        <span>
          <strong>{todo.title}</strong>
          <small>{formatScheduleTime(todo)}</small>
        </span>
        <em>{formatTodoStatus(todo.todo_status)}</em>
      </button>
      <div className="swipe-action right done"><Check size={18} />완료</div>
    </div>
  );
}
