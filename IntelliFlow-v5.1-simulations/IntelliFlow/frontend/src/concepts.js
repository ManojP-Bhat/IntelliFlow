// Groups the 15 lessons into a simple "course map" so students are not shown one long list.
// Tones map to CSS classes (.tone-green ...) that colour each group.
export const CATEGORIES = [
  { id: 'basics', label: 'Basics', hint: 'Start here', tone: 'green', items: ['Array Traversal', 'Recursion'] },
  { id: 'searching', label: 'Searching', hint: 'Finding a value', tone: 'teal', items: ['Linear Search', 'Binary Search'] },
  { id: 'sorting', label: 'Sorting', hint: 'Putting things in order', tone: 'amber', items: ['Sorting', 'Bubble Sort', 'Merge Sort', 'Quick Sort'] },
  { id: 'techniques', label: 'Problem-solving techniques', hint: 'Patterns that make code faster', tone: 'violet', items: ['Two Pointer', 'Sliding Window', 'Hashing'] },
  { id: 'structures', label: 'Data structures', hint: 'Ways to organise data', tone: 'blue', items: ['Stack', 'Queue', 'Linked List', 'Tree Traversal'] },
];

/** The suggested order of study (the same order as the map, top to bottom). */
export const ORDER = CATEGORIES.flatMap((c) => c.items);

// "General Programming" is a fallback shown when no pattern is found - it is not a topic to study.
export const HIDDEN = ['General Programming'];

export function categoryOf(name) {
  return CATEGORIES.find((c) => c.items.includes(name)) || null;
}
export const toneOf = (name) => categoryOf(name)?.tone || 'slate';

/** Combine the API's concept list with the categories above. Unknown new concepts go into "More topics". */
export function buildMap(apiList) {
  const byName = new Map((apiList || []).map((c) => [c.name, c]));
  const groups = CATEGORIES.map((cat) => ({
    ...cat,
    concepts: cat.items.map((n) => byName.get(n)).filter(Boolean),
  }));
  const known = new Set(ORDER);
  const extra = (apiList || []).filter((c) => !known.has(c.name) && !HIDDEN.includes(c.name));
  if (extra.length) groups.push({ id: 'more', label: 'More topics', hint: '', tone: 'slate', items: extra.map((c) => c.name), concepts: extra });
  return groups.filter((g) => g.concepts.length > 0);
}

/** Lessons that have an interactive animation in the Visualizer tab. */
export const VISUALIZABLE = ['Binary Search', 'Linear Search', 'Bubble Sort'];
