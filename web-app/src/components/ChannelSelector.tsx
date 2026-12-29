import { Mail, MessageCircle, Smartphone } from 'lucide-react';
import type { OtpChannel } from '../types/api';

const CHANNELS: Array<{ value: OtpChannel; label: string; icon: typeof Mail }> = [
  { value: 'EMAIL', label: 'Email', icon: Mail },
  { value: 'WHATSAPP', label: 'WhatsApp', icon: MessageCircle },
  { value: 'SMS', label: 'SMS', icon: Smartphone },
];

export function ChannelSelector({
  value,
  onChange,
  disabled = false,
}: {
  value: OtpChannel;
  onChange: (channel: OtpChannel) => void;
  disabled?: boolean;
}) {
  return (
    <div className="grid grid-cols-3 gap-2">
      {CHANNELS.map(({ value: ch, label, icon: Icon }) => {
        const active = value === ch;
        return (
          <button
            key={ch}
            type="button"
            disabled={disabled}
            onClick={() => onChange(ch)}
            className={`flex items-center justify-center gap-1.5 rounded-lg border px-2.5 py-2 text-xs font-medium transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500 disabled:opacity-50 ${
              active
                ? 'border-indigo-500 bg-indigo-50 text-indigo-700'
                : 'border-slate-200 bg-white text-slate-600 hover:border-slate-300 hover:bg-slate-50'
            }`}
          >
            <Icon className="h-3.5 w-3.5" />
            {label}
          </button>
        );
      })}
    </div>
  );
}
