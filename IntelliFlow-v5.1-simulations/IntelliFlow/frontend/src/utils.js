// Small helpers shared by several pages.
export const LANG_LABEL = { JAVA: 'Java', PYTHON: 'Python', CPP: 'C++' };

export const scoreColor = (s) => (s >= 85 ? '#15803d' : s >= 70 ? '#4338ca' : s >= 55 ? '#b45309' : '#b91c1c');
export const scoreLabel = (s) => (s >= 85 ? 'Excellent' : s >= 70 ? 'Good' : s >= 55 ? 'Fair' : 'Needs work');

export function formatDate(iso) {
  if (!iso) return '';
  try {
    return new Date(iso).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' });
  } catch {
    return '';
  }
}

export function formatDateTime(iso) {
  if (!iso) return '';
  try {
    return new Date(iso).toLocaleString(undefined, { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  } catch {
    return '';
  }
}
