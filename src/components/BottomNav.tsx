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
  const activeIndex = Math.max(
    0,
    BOTTOM_ITEMS.findIndex((item) => item.id === activeTab)
  );

  return (
    <div className="pointer-events-none fixed inset-x-0 bottom-0 z-40 flex justify-center bg-gradient-to-t from-black/85 via-black/45 to-transparent px-3.5 pt-3 pb-[max(0.65rem,env(safe-area-inset-bottom))] md:hidden">
      <nav
        aria-label="شريط التنقل السفلي"
        className="pointer-events-auto relative w-full max-w-[520px] overflow-hidden rounded-[28px] border border-white/20 bg-gradient-to-b from-[#171720]/82 via-[#0e0e14]/88 to-[#07070b]/94 p-1.5 shadow-[0_18px_42px_rgba(0,0,0,0.85),0_0_24px_rgba(229,169,60,0.14)] backdrop-blur-2xl"
      >
        {/* Top glass specular highlight */}
        <span
          aria-hidden="true"
          className="pointer-events-none absolute inset-x-4 top-0 h-px bg-gradient-to-r from-transparent via-amber-300/60 to-transparent"
        />

        <div className="relative grid grid-cols-5 items-center">
          {/* Sliding golden glass active pill (RTL-aware via inset-inline-start) */}
          <div
            aria-hidden="true"
            className="pointer-events-none absolute top-0 bottom-0 w-1/5 px-0.5 transition-all duration-300 ease-[cubic-bezier(0.22,1,0.36,1)]"
            style={{ insetInlineStart: `${activeIndex * 20}%` }}
          >
            <div className="relative h-full w-full rounded-[22px] border border-amber-400/50 bg-gradient-to-b from-amber-400/20 via-[#241B0B]/60 to-amber-500/5 shadow-[0_0_20px_rgba(229,169,60,0.22)]">
              <span className="mx-auto mt-1 block h-[2.5px] w-5 rounded-full bg-gradient-to-r from-amber-400/60 via-amber-200 to-amber-400/60" />
            </div>
          </div>

          {BOTTOM_ITEMS.map(({ id, label, icon: Icon }) => {
            const active = activeTab === id;
            return (
              <button
                key={id}
                type="button"
                aria-current={active ? 'page' : undefined}
                onClick={() => onNavigate(id)}
                className={`group relative z-10 flex h-[54px] flex-col items-center justify-center gap-1 rounded-[22px] text-[10.5px] transition-all duration-200 active:scale-90 ${
                  active
                    ? 'font-bold text-[#F6F6FA]'
                    : 'font-medium text-zinc-400 hover:text-zinc-200'
                }`}
              >
                <span
                  className={`relative flex h-6 w-6 items-center justify-center transition-transform duration-300 ${
                    active ? '-translate-y-0.5 scale-110' : 'scale-100'
                  }`}
                >
                  {active && (
                    <span
                      aria-hidden="true"
                      className="absolute inset-0 rounded-full bg-amber-400/35 blur-md"
                    />
                  )}
                  <Icon
                    className={`relative h-[19px] w-[19px] transition-colors duration-200 ${
                      active ? 'text-[#F6C453]' : 'text-zinc-400 group-hover:text-zinc-200'
                    }`}
                  />
                </span>
                <span className="whitespace-nowrap leading-none">{label}</span>
              </button>
            );
          })}
        </div>
      </nav>
    </div>
  );
}
