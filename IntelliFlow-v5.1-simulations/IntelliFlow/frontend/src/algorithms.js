// Step-by-step "frames" for the visualizer (also used by the small demo on the Home page).
// Each function returns a list of frames the student can walk through one at a time.

export function binarySearchSteps(input, target) {
  const arr = [...input].sort((a, b) => a - b);
  const steps = [];
  let lo = 0, hi = arr.length - 1, comparisons = 0;
  steps.push({ arr, lo, hi, text: `Binary search needs a sorted array: [${arr.join(', ')}]. We are looking for ${target}. The search range is index ${lo} to ${hi}.` });
  while (lo <= hi) {
    const mid = Math.floor((lo + hi) / 2);
    comparisons++;
    steps.push({ arr, lo, hi, mid, text: `Look at the middle: mid = floor((${lo} + ${hi}) / 2) = ${mid}. Compare arr[${mid}] = ${arr[mid]} with ${target}.` });
    if (arr[mid] === target) {
      steps.push({ arr, lo, hi, mid, found: mid, text: `${arr[mid]} equals ${target}, so it is found at index ${mid}, after only ${comparisons} comparison${comparisons > 1 ? 's' : ''}.` });
      return steps;
    }
    if (arr[mid] < target) {
      lo = mid + 1;
      steps.push({ arr, lo, hi, text: `${arr[mid]} is smaller than ${target}, so the target can only be on the right. Throw away the left half: low = ${lo}.` });
    } else {
      hi = mid - 1;
      steps.push({ arr, lo, hi, text: `${arr[mid]} is bigger than ${target}, so the target can only be on the left. Throw away the right half: high = ${hi}.` });
    }
  }
  steps.push({ arr, lo: 1, hi: 0, text: `The search range is empty (low is past high), so ${target} is not in the array. Result: -1.` });
  return steps;
}

export function linearSearchSteps(arr, target) {
  const steps = [{ arr, text: `Linear search checks every element from left to right until it finds ${target}.` }];
  for (let i = 0; i < arr.length; i++) {
    steps.push({ arr, cur: i, text: `i = ${i}: is arr[${i}] = ${arr[i]} equal to ${target}? ${arr[i] === target ? 'Yes!' : 'No, move on.'}` });
    if (arr[i] === target) {
      steps.push({ arr, cur: i, found: i, text: `Found ${target} at index ${i} after ${i + 1} check${i > 0 ? 's' : ''}.` });
      return steps;
    }
  }
  steps.push({ arr, text: `Reached the end without a match, so ${target} is not in the array (all ${arr.length} elements were checked). Result: -1.` });
  return steps;
}

export function bubbleSortSteps(input) {
  const arr = [...input];
  const n = arr.length;
  const steps = [{ arr: [...arr], sortedFrom: n, text: `Unsorted: [${arr.join(', ')}]. Each pass pushes the largest remaining value to the end.` }];
  for (let i = 0; i < n - 1; i++) {
    let swapped = false;
    for (let j = 0; j < n - i - 1; j++) {
      steps.push({ arr: [...arr], cmp: [j, j + 1], sortedFrom: n - i, text: `Pass ${i + 1}: compare ${arr[j]} and ${arr[j + 1]}.${arr[j] > arr[j + 1] ? ' The left one is bigger, so swap them.' : ' Already in order, so no swap.'}` });
      if (arr[j] > arr[j + 1]) {
        [arr[j], arr[j + 1]] = [arr[j + 1], arr[j]];
        swapped = true;
        steps.push({ arr: [...arr], swap: [j, j + 1], sortedFrom: n - i, text: `Swapped. The array is now [${arr.join(', ')}].` });
      }
    }
    steps.push({ arr: [...arr], sortedFrom: n - i - 1, text: `End of pass ${i + 1}: ${arr[n - i - 1]} is now in its final place.` });
    if (!swapped) break;
  }
  steps.push({ arr: [...arr], sortedFrom: 0, text: `Sorted: [${arr.join(', ')}].` });
  return steps;
}

export const ALGOS = {
  'Binary Search': { needsTarget: true, build: binarySearchSteps, def: '2, 5, 8, 12, 16, 23, 38', target: 23, tip: 'Watch the faded cells: every comparison throws half of the array away.' },
  'Linear Search': { needsTarget: true, build: linearSearchSteps, def: '8, 3, 5, 9, 1', target: 5, tip: 'Notice it has to look at cells one by one, so a long array means many checks.' },
  'Bubble Sort': { needsTarget: false, build: bubbleSortSteps, def: '5, 1, 4, 2, 8', target: 0, tip: 'After each pass the biggest value "bubbles" to the right and stays there.' },
};

/** Parse "5, 1, 4" into numbers. Returns null if the list is not 2-12 whole numbers. */
export function parseNumbers(text) {
  const nums = String(text).split(',').map((s) => s.trim()).filter(Boolean).map((s) => Number(s));
  if (nums.length < 2 || nums.length > 12) return null;
  if (nums.some((x) => !Number.isInteger(x))) return null;
  return nums;
}
