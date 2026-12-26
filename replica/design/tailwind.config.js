// Tailwind mapping for the Vcode Pro brand site / prototypes.
// Components use role names (bg-surface, text-muted), never raw hex.
const vc = (name) => `var(--vc-${name})`;
module.exports = {
  theme: {
    extend: {
      colors: {
        bg: vc('bg'), surface: vc('surface'), 'surface-raised': vc('surface-raised'),
        border: vc('border'), 'border-input': vc('border-input'),
        text: vc('text'), 'text-muted': vc('text-muted'),
        accent: vc('accent'), 'accent-soft': vc('accent-soft'),
        'on-accent': vc('on-accent'), 'on-accent-soft': vc('on-accent-soft'),
        danger: vc('danger'), 'danger-soft': vc('danger-soft'),
        success: vc('success'), 'success-soft': vc('success-soft'),
        warning: vc('warning'), 'warning-soft': vc('warning-soft'),
      },
      fontFamily: { sans: ['Manrope', 'system-ui', 'sans-serif'], mono: ['JetBrains Mono', 'ui-monospace', 'monospace'] },
      borderRadius: { sm: vc('radius-sm'), md: vc('radius-md'), lg: vc('radius-lg'), xl: vc('radius-xl'), pill: vc('radius-pill') },
      boxShadow: { card: vc('shadow-card'), pop: vc('shadow-pop') },
    },
  },
};
