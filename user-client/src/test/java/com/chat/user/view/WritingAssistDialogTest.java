package com.chat.user.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.enums.WritingAssistMode;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class WritingAssistDialogTest {
  @Test
  void requestsSuggestionAndRevisionFromTheServerWithoutChangingOriginalDraft() throws Exception {
    ArrayList<String> accepted = new ArrayList<>();
    ArrayList<WritingAssistMode> requestedModes = new ArrayList<>();
    WritingAssistDialog dialog =
        new WritingAssistDialog(
            "Original draft",
            (mode, draft) -> {
              requestedModes.add(mode);
              return CompletableFuture.completedFuture(mode + ": " + draft);
            },
            accepted::add);

    dialog.getGenerateButton().doClick();
    flushUi();
    String suggestion = dialog.getPreview().getText();
    dialog.getModeSelector().setSelectedItem(WritingAssistDialog.Mode.REVISE);
    dialog.getGenerateButton().doClick();
    flushUi();
    String revision = dialog.getPreview().getText();

    assertFalse(suggestion.equals(revision));
    assertTrue(revision.contains("Original draft"));
    assertEquals(
        java.util.List.of(WritingAssistMode.SUGGEST, WritingAssistMode.REVISE), requestedModes);
    assertTrue(accepted.isEmpty());
  }

  @Test
  void acceptingInsertsServerSuggestionOnlyWhenExplicitlyChosen() throws Exception {
    ArrayList<String> accepted = new ArrayList<>();
    WritingAssistDialog dialog =
        new WritingAssistDialog(
            "Draft to improve",
            (mode, draft) -> CompletableFuture.completedFuture("Suggested: " + draft),
            accepted::add);

    dialog.getGenerateButton().doClick();
    flushUi();

    dialog.acceptPreview();

    assertTrue(dialog.isAccepted());
    assertEquals(1, accepted.size());
    assertEquals(dialog.getPreview().getText(), accepted.get(0));
  }

  @Test
  void discardDoesNotInvokeDraftUpdateHandler() {
    ArrayList<String> accepted = new ArrayList<>();
    WritingAssistDialog dialog =
        new WritingAssistDialog(
            "Draft to keep",
            (mode, draft) -> CompletableFuture.completedFuture("Suggested: " + draft),
            accepted::add);
    javax.swing.JButton discard = findButton(dialog, "Discard");
    discard.doClick();

    assertFalse(dialog.isAccepted());
    assertTrue(accepted.isEmpty());
  }

  private javax.swing.JButton findButton(java.awt.Container container, String text) {
    javax.swing.JButton button = findButtonRecursively(container, text);
    assertNotNull(button);
    return button;
  }

  private javax.swing.JButton findButtonRecursively(java.awt.Container container, String text) {
    for (java.awt.Component component : container.getComponents()) {
      if (component instanceof javax.swing.JButton button && button.getText().equals(text)) {
        return button;
      }
      if (component instanceof java.awt.Container nested) {
        javax.swing.JButton found = findButtonRecursively(nested, text);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }

  private void flushUi() throws Exception {
    javax.swing.SwingUtilities.invokeAndWait(() -> {});
  }
}
