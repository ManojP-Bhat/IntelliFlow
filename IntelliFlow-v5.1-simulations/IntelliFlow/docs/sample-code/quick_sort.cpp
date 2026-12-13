#include <vector>
#include <algorithm>
void quickSort(std::vector<int>& a, int lo, int hi) {
    if (lo >= hi) return;
    int pivot = a[hi];
    int p = lo;
    for (int i = lo; i < hi; i++) {
        if (a[i] < pivot) std::swap(a[i], a[p++]);
    }
    std::swap(a[p], a[hi]);
    quickSort(a, lo, p - 1);
    quickSort(a, p + 1, hi);
}
