package dev.mannion.outlinec;

import org.json.JSONException;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import dev.mannion.outlinec.Outline.Node;
import dev.mannion.outlinec.Outline.Row;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class OutlineTest {
    private final Outline outline = new Outline();

    @Test public void rowsKeepTextAndDepthTogetherInTreeOrder() {
        Node root = outline.add("root", null);
        Node child = outline.add("child", root);
        outline.add("grandchild", child);
        outline.add("another root", null);
        outline.rename(child, "renamed");
        assertRows(outline, "0:root", "1:renamed", "2:grandchild", "0:another root");
    }

    @Test public void collapsedBranchesHideDescendantsAndAddingAChildReopensThem() {
        Node root = outline.add("root", null);
        Node child = outline.add("child", root);
        assertFalse(outline.toggleCollapse(child));
        assertTrue(outline.toggleCollapse(root));
        assertRows(outline, "0:root");
        outline.add("new child", root);
        assertFalse(root.isCollapsed());
        assertRows(outline, "0:root", "1:child", "1:new child");
    }

    @Test public void indentAndOutdentRetainSubtreesAndSiblingOrder() {
        Node first = outline.add("first", null);
        outline.add("existing", first);
        Node moved = outline.add("moved", null);
        outline.add("descendant", moved);
        outline.add("last", null);
        assertTrue(outline.toggleCollapse(first));
        assertTrue(outline.indent(moved));
        assertFalse(first.isCollapsed());
        assertRows(outline, "0:first", "1:existing", "1:moved", "2:descendant", "0:last");
        assertTrue(outline.outdent(moved));
        assertRows(outline, "0:first", "1:existing", "0:moved", "1:descendant", "0:last");
    }

    @Test public void movingPastAnOutlineBoundaryLeavesTreeUnchanged() {
        Node root = outline.add("root", null);
        Node child = outline.add("only child", root);
        assertFalse(outline.indent(root));
        assertFalse(outline.indent(child));
        assertFalse(outline.outdent(root));
        assertRows(outline, "0:root", "1:only child");
    }

    @Test public void deletingANodeRemovesItsSubtreeOnly() {
        Node root = outline.add("root", null);
        Node doomed = outline.add("delete me", root);
        outline.add("descendant", doomed);
        outline.add("keep me", root);
        outline.delete(doomed);
        assertEquals(1, root.childCount());
        assertRows(outline, "0:root", "1:keep me");
    }

    @Test public void undoRestoresTheLeafToItsParentAndOriginalPosition() {
        Node root = outline.add("root", null);
        Node first = outline.add("first", root);
        outline.add("last", root);
        outline.delete(first);
        assertTrue(outline.canUndoLeafDeletion());
        assertEquals(first, outline.undoLeafDeletion());
        assertFalse(outline.canUndoLeafDeletion());
        assertRows(outline, "0:root", "1:first", "1:last");
    }

    @Test public void deletingASubtreeDoesNotOfferLeafUndo() {
        Node root = outline.add("root", null);
        Node leaf = outline.add("leaf", root);
        outline.add("keep", root);
        outline.delete(leaf);
        outline.delete(root);
        assertFalse(outline.canUndoLeafDeletion());
    }

    @Test public void legacyJsonRoundTripsUnicodeCollapseAndParentLinks() throws JSONException {
        Outline loaded = Outline.fromJson("[{\"text\":\"Café\",\"collapsed\":true,"
                + "\"children\":[{\"text\":\"A \\\"quote\\\"\"}]}]");
        Outline restored = Outline.fromJson(loaded.toJson());
        Node root = restored.visibleRows().get(0).node;
        assertTrue(root.isCollapsed());
        assertRows(restored, "0:Café");
        assertTrue(restored.toggleCollapse(root));
        Node child = restored.visibleRows().get(1).node;
        assertRows(restored, "0:Café", "1:A \"quote\"");
        assertTrue(restored.outdent(child));
        assertRows(restored, "0:Café", "0:A \"quote\"");
    }

    @Test public void emptyOutlineRoundTrips() throws JSONException {
        Node only = outline.add("last item", null);
        outline.delete(only);
        assertEquals("[]", outline.toJson());
        assertTrue(Outline.fromJson(outline.toJson()).visibleRows().isEmpty());
    }

    private static void assertRows(Outline model, String... expected) {
        List<String> actual = new ArrayList<>();
        for (Row row : model.visibleRows()) actual.add(row.depth + ":" + row.node.text());
        assertEquals(Arrays.asList(expected), actual);
    }
}
