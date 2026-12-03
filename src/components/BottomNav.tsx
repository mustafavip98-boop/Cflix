import { Bookmark, Home, Puzzle, Search, Settings } from 'lucide-react';
import { NavTab } from './TopBar';

interface BottomNavProps {
  activeTab: NavTab;
  onNavigate: (tab: NavTab) => void;
}

const BOTTOM_ITEMS: Array<{ id: NavTab; label: string; icon: typeof Home }> = [
  { id: 'home', label: 'الرئيسية', icon: Home },
  { id: 'search', label: 'البحث', icon: Search },
  { id: 'library', label: 'مكتبتي', icon: Bookmark },
  { id: 'plugins', label: 'الإضافات', icon: Puzzle },
  { id: 'settings', label: 'الإعدادات', icon: Settings },
];

export function BottomNav({ activeTab, onNavigate }: BottomNavProps) {
  return (
    <nav
      aria-label="شريط التنقل السفلي"
      className="fixed inset-x-0 bottom-0 z-40 border-t border-white/10 bg-[#0A0A0E]/92 backdrop-blur-xl shadow-[0_-12px_32px_rgba(0,0,0,0.75)] md:hidden"
    >
      <div className="mx-auto grid max-w-lg grid-cols-5 px-2 pb-[max(0.35rem,env(safe-area-inset-bottom))] pt-1">
        {BOTTOM_ITEMS.map(({ id, label, icon: Icon }) => {
          const active = activeTab === id;
          return (
            <button
              key={id}
              type="button"
              aria-current={active ? 'page' : undefined}
              onClick={() => onNavigate(id)}
              className={`group relative flex flex-col items-center justify-center gap-1 rounded-xl py-1.5 text-[11px] transition-all duration-200 active:scale-95 ${
                active
                  ? 'font-bold text-amber-400'
                  : 'font-medium text-zinc-400 hover:text-zinc-200'
              }`}
            >
              <span
                aria-hidden="true"
                className={`h-[2.5px] rounded-full transition-all duration-300 ${
                  active ? 'w-6 bg-amber-400 opacity-100' : 'w-0 bg-amber-400/0 opacity-0'
                }`}
              />
              <span
                className={`flex h-7 w-11 items-center justify-center rounded-full border transition-all duration-300 ${
                  active
                    ? 'scale-105 border-amber-400/35 bg-amber-500/15 shadow-[0_0_14px_rgba(229,169,60,0.2)]'
                    : 'border-transparent bg-transparent group-hover:bg-white/[0.04]'
                }`}
              >
                <Icon className={`h-[17px] w-[17px] transition-transform duration-300 ${active ? 'scale-105' : ''}`} />
              </span>
              <span className="whitespace-nowrap leading-none">{label}</span>
            </button>
          );
        })}
      </div>
    </nav>
  );
}
