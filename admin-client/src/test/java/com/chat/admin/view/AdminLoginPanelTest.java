package com.chat.admin.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.awt.Component;
import java.awt.Container;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class AdminLoginPanelTest {

  @Test
  void togglesPasswordVisibilityWithShowHideButton() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          AdminLoginPanel panel = new AdminLoginPanel(result -> {});
          char masked = panel.getPasswordField().getEchoChar();
          assertNotEquals((char) 0, masked);
          assertEquals("Show", panel.getToggleEchoButton().getText());

          panel.getToggleEchoButton().doClick();
          assertEquals((char) 0, panel.getPasswordField().getEchoChar());
          assertEquals("Hide", panel.getToggleEchoButton().getText());

          panel.getToggleEchoButton().doClick();
          assertEquals(masked, panel.getPasswordField().getEchoChar());
          assertEquals("Show", panel.getToggleEchoButton().getText());
        });
  }

  @Test
  void loginPanelAndMainFrameContainNoVersionOrFlatLafLabels() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          AdminLoginPanel loginPanel = new AdminLoginPanel(result -> {});
          assertNoForbiddenText(loginPanel);

          AdminMainFrame mainFrame = new AdminMainFrame("admin_dev");
          assertNoForbiddenText(mainFrame);
        });
  }

  private static void assertNoForbiddenText(Container container) {
    for (Component child : container.getComponents()) {
      String text = null;
      if (child instanceof JLabel label) {
        text = label.getText();
      } else if (child instanceof AbstractButton button) {
        text = button.getText();
      }
      if (text != null) {
        String lower = text.toLowerCase();
        assertFalse(lower.contains("v1.0"), "Unexpected v1.0 label: " + text);
        assertFalse(lower.contains("flatlaf"), "Unexpected FlatLaf label: " + text);
      }
      if (child instanceof Container nested) {
        assertNoForbiddenText(nested);
      }
    }
  }
}
