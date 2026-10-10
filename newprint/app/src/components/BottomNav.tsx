// ============================================
// MXW01 Print Pro - Alt Navigasyon (Düzeltilmiş)
// ============================================

import { useLocation, useNavigate } from 'react-router-dom';
import { Home, PlusCircle, LayoutTemplate, Zap, Settings, Youtube, Mic } from 'lucide-react';
import { cn } from '@/lib/utils';

const navItems = [
  { id: 'home', label: 'Ana Sayfa', icon: Home, path: '/' },
  { id: 'add', label: 'Ekle', icon: PlusCircle, path: '/add' },
  { id: 'templates', label: 'Şablonlar', icon: LayoutTemplate, path: '/templates' },
  { id: 'st', label: 'ST', icon: Zap, path: '/st' },
  { id: 'youtube', label: 'YouTube', icon: Youtube, path: '/youtube' },
  { id: 'voicemorph', label: 'Voice', icon: Mic, path: '/voicemorph' },
  { id: 'settings', label: 'Ayarlar', icon: Settings, path: '/settings' },
];

export default function BottomNav() {
  const location = useLocation();
  const navigate = useNavigate();
  
  const isActive = (path: string) => {
    if (path === '/') {
      return location.pathname === '/';
    }
    return location.pathname.startsWith(path);
  };

  return (
    <nav className="fixed bottom-0 left-0 right-0 z-50 bg-background/95 backdrop-blur-lg border-t safe-area-pb">
      <div className="flex items-center justify-around h-16 max-w-lg mx-auto">
        {navItems.map((item) => {
          const Icon = item.icon;
          const active = isActive(item.path);
          
          return (
            <button
              key={item.id}
              onClick={() => navigate(item.path)}
              className={cn(
                "flex flex-col items-center justify-center flex-1 h-full",
                "transition-all duration-200",
                active 
                  ? "text-primary" 
                  : "text-muted-foreground hover:text-foreground"
              )}
            >
              <div className={cn(
                "relative p-2 rounded-xl transition-all duration-200",
                active && "bg-primary/10"
              )}>
                <Icon className={cn(
                  "w-6 h-6 transition-transform duration-200",
                  active && "scale-110"
                )} />
                {active && (
                  <span className="absolute -bottom-1 left-1/2 -translate-x-1/2 w-1 h-1 bg-primary rounded-full" />
                )}
              </div>
              <span className={cn(
                "text-xs mt-0.5 transition-all duration-200",
                active ? "font-medium" : "font-normal"
              )}>
                {item.label}
              </span>
            </button>
          );
        })}
      </div>
    </nav>
  );
}
