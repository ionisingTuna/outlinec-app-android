package dev.mannion.outlinec;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Owns the outline tree and the rules for editing it. Has no Android UI dependencies. */
final class Outline {
    static final class Node {
        private String text;
        private final List<Node> children = new ArrayList<>();
        private boolean collapsed;
        private Node parent;

        private Node(String text, Node parent) {
            this.text = text;
            this.parent = parent;
        }

        String text() { return text; }
        int childCount() { return children.size(); }
        boolean isCollapsed() { return collapsed; }
    }

    static final class Row {
        final Node node;
        final int depth;

        private Row(Node node, int depth) {
            this.node = node;
            this.depth = depth;
        }
    }

    private final List<Node> roots = new ArrayList<>();
    private Node deletedLeaf;
    private int deletedIndex;

    Node add(String text, Node parent) {
        Node node = new Node(text, parent);
        siblings(node).add(node);
        if (parent != null) parent.collapsed = false;
        return node;
    }

    void rename(Node node, String text) {
        node.text = text;
    }

    boolean toggleCollapse(Node node) {
        if (node.children.isEmpty()) return false;
        node.collapsed = !node.collapsed;
        return true;
    }

    boolean indent(Node node) {
        List<Node> siblings = siblings(node);
        int index = siblings.indexOf(node);
        if (index <= 0) return false;
        Node parent = siblings.get(index - 1);
        siblings.remove(index);
        parent.children.add(node);
        node.parent = parent;
        parent.collapsed = false;
        return true;
    }

    boolean outdent(Node node) {
        Node parent = node.parent;
        if (parent == null) return false;
        List<Node> parentSiblings = siblings(parent);
        int index = parentSiblings.indexOf(parent);
        parent.children.remove(node);
        parentSiblings.add(index + 1, node);
        node.parent = parent.parent;
        return true;
    }

    void delete(Node node) {
        List<Node> items = siblings(node);
        int position = items.indexOf(node);
        if (position < 0) return;
        items.remove(position);
        deletedLeaf = node.children.isEmpty() ? node : null;
        deletedIndex = position;
    }

    boolean canUndoLeafDeletion() { return deletedLeaf != null; }

    Node undoLeafDeletion() {
        Node node = deletedLeaf;
        if (node == null) return null;
        deletedLeaf = null;
        List<Node> items = siblings(node);
        items.add(Math.min(deletedIndex, items.size()), node);
        for (Node parent = node.parent; parent != null; parent = parent.parent) parent.collapsed = false;
        return node;
    }

    private List<Node> siblings(Node node) {
        return node.parent == null ? roots : node.parent.children;
    }

    List<Row> visibleRows() {
        List<Row> rows = new ArrayList<>();
        appendRows(rows, roots, 0);
        return rows;
    }

    private static void appendRows(List<Row> rows, List<Node> nodes, int depth) {
        for (Node node : nodes) {
            rows.add(new Row(node, depth));
            if (!node.collapsed) appendRows(rows, node.children, depth + 1);
        }
    }

    String toJson() throws JSONException {
        return encode(roots).toString();
    }

    private static JSONArray encode(List<Node> nodes) throws JSONException {
        JSONArray array = new JSONArray();
        for (Node node : nodes) {
            array.put(new JSONObject()
                    .put("text", node.text)
                    .put("collapsed", node.collapsed)
                    .put("children", encode(node.children)));
        }
        return array;
    }

    static Outline fromJson(String json) throws JSONException {
        Outline outline = new Outline();
        decode(new JSONArray(json), outline.roots, null);
        return outline;
    }

    private static void decode(JSONArray array, List<Node> nodes, Node parent) throws JSONException {
        for (int i = 0; i < array.length(); i++) {
            JSONObject object = array.getJSONObject(i);
            Node node = new Node(object.optString("text", ""), parent);
            node.collapsed = object.optBoolean("collapsed", false);
            JSONArray children = object.optJSONArray("children");
            if (children != null) decode(children, node.children, node);
            nodes.add(node);
        }
    }
}
