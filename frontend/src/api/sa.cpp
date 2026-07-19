#include <iomanip>
#include <iostream>
#include <map>
#include <queue>
#include <string>
#include <vector>
using namespace std;
 
struct Node {
    char ch;
    int weight;
    int order;
    Node *left;
    Node *right;
 
    Node(char c, int w, int o) : ch(c), weight(w), order(o), left(NULL), right(NULL) {}
    Node(Node *l, Node *r, int o) : ch('\0'), weight(l->weight + r->weight), order(o), left(l), right(r) {}
};
 
struct Compare {
    // priority_queue is a max heap by default, so reverse the comparison to get
    // the node with the smallest weight first.
    bool operator()(Node *a, Node *b) const {
        if (a->weight != b->weight) return a->weight > b->weight;
        return a->order > b->order;
    }
};
 
void getCode(Node *root, const string &path, map<char, string> &codes) {
    if (root == NULL) return;
    // A leaf node stores one original character. The current path is its code.
    if (root->left == NULL && root->right == NULL) {
        codes[root->ch] = path.empty() ? "0" : path;
        return;
    }
    // The left branch is coded as 0, and the right branch is coded as 1.
    getCode(root->left, path + "0", codes);
    getCode(root->right, path + "1", codes);
}
 
void releaseTree(Node *root) {
    if (root == NULL) return;
    releaseTree(root->left);
    releaseTree(root->right);
    delete root;
}
 
int main() {
    vector<char> letters;
    vector<int> weights;
    letters.push_back('A'); weights.push_back(8);
    letters.push_back('B'); weights.push_back(25);
    letters.push_back('C'); weights.push_back(4);
    letters.push_back('D'); weights.push_back(30);
    letters.push_back('E'); weights.push_back(9);
    letters.push_back('F'); weights.push_back(12);
    letters.push_back('G'); weights.push_back(7);
    letters.push_back('H'); weights.push_back(5);
 
    priority_queue<Node *, vector<Node *>, Compare> pq;
    int order = 0;
    for (int i = 0; i < (int)letters.size(); ++i) {
        // Put every character into the priority queue as an initial leaf node.
        pq.push(new Node(letters[i], weights[i], order++));
    }
 
    while (pq.size() > 1) {
        // Greedy choice: merge the two nodes with the smallest weights.
        Node *left = pq.top();
        pq.pop();
        Node *right = pq.top();
        pq.pop();
        pq.push(new Node(left, right, order++));
    }
 
    Node *root = pq.top();
    map<char, string> codes;
    getCode(root, "", codes);
 
    int wpl = 0;
    cout << "Huffman Coding Result" << endl;
    cout << left << setw(8) << "Letter" << setw(10) << "Weight(%)" << "Code" << endl;
    for (int i = 0; i < (int)letters.size(); ++i) {
        char ch = letters[i];
        wpl += weights[i] * (int)codes[ch].length();
        cout << left << setw(8) << ch << setw(10) << weights[i] << codes[ch] << endl;
    }
    cout << "WPL = " << wpl << endl;
    cout << fixed << setprecision(2);
    cout << "Average length = " << wpl / 100.0 << " bits/character" << endl;
 
    releaseTree(root);
    return 0;
}
