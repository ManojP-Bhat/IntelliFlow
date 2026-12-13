// Starter code shown in the editor, like LeetCode's default code box.
// The student writes their solution inside main (or replaces the whole thing).
export const TEMPLATES = {
  JAVA: `class Main {
    public static void main(String[] args) {
        // Write your code here

    }
}
`,
  PYTHON: `def main():
    # Write your code here
    pass


if __name__ == "__main__":
    main()
`,
  CPP: `#include <iostream>
using namespace std;

int main() {
    // Write your code here

    return 0;
}
`,
};

export const templateFor = (language) => TEMPLATES[language] || '';

/** true when the box is empty or still holds an untouched starter template (so it is safe to swap it). */
export const isUntouched = (code) => !code.trim() || Object.values(TEMPLATES).some((t) => t.trim() === code.trim());
