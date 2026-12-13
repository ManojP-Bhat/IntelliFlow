#include <bits/stdc++.h>
using namespace std;

int maxSum(vector<int> nums, int k) {
    int windowSum = 0;
    for (int i = 0; i < k; i++) windowSum += nums[i];
    int best = windowSum;
    for (int i = k; i < nums.size(); i++) {
        windowSum += nums[i] - nums[i - k];
        best = max(best, windowSum);
    }
    return best;
}

int main() {
    int *p = new int[10];
    cout << maxSum({2,1,5,1,3,2}, 3) << endl;
}
