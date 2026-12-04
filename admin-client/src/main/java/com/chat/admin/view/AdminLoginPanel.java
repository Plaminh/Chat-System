package com.chat.admin.view;

import com.chat.admin.controller.AdminAuthController;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.ui.ChatTheme;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRootPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 * Administrative sign-in panel styled identically to the User Client login card.
 *
 * <p>Validates administrator credentials via {@link AdminAuthController} before notifying the host
 * window to switch to {@link AdminMainFrame}.
 */
public final class AdminLoginPanel extends JPanel {
  private static final int FORM_WIDTH = 360;

  private final AdminAuthController authController;
  private final Consumer<AdminAuthController.AuthResult> authenticatedHandler;
  private final JTextField usernameField = ChatTheme.createTextField(32);
  private final JPasswordField passwordField = new JPasswordField(32);
  private final JButton toggleEchoButton = ChatTheme.createSecondaryButton("Show");
  private final JLabel feedbackLabel = new JLabel(" ", SwingConstants.CENTER);
  private final JButton signInButton = ChatTheme.createPrimaryButton("Sign In");
  private final char defaultEchoChar;

  public AdminLoginPanel(Consumer<AdminAuthController.AuthResult> authenticatedHandler) {
    this(new AdminAuthController(), authenticatedHandler);
  }

  public AdminLoginPanel(
      AdminAuthController authController,
      Consumer<AdminAuthController.AuthResult> authenticatedHandler) {
    super(new BorderLayout());
    this.authController = authController != null ? authController : new AdminAuthController();
    this.authenticatedHandler =
        Objects.requireNonNull(authenticatedHandler, "authenticatedHandler");
    this.defaultEchoChar = passwordField.getEchoChar();
    buildContent();
  }

  @Override
  public void addNotify() {
    super.addNotify();
    JRootPane rootPane = SwingUtilities.getRootPane(this);
    if (rootPane != null) {
      rootPane.setDefaultButton(signInButton);
    }
  }

  JTextField getUsernameField() {
    return usernameField;
  }

  JPasswordField getPasswordField() {
    return passwordField;
  }

  JButton getToggleEchoButton() {
    return toggleEchoButton;
  }

  JButton getSignInButton() {
    return signInButton;
  }

  JLabel getFeedbackLabel() {
    return feedbackLabel;
  }

  private void buildContent() {
    setBackground(ChatTheme.CANVAS_BG);

    JPanel card = new JPanel(new BorderLayout());
    card.setBackground(ChatTheme.SURFACE_WHITE);
    card.setBorder(BorderFactory.createLineBorder(ChatTheme.BORDER));
    card.setPreferredSize(new Dimension(480, 560));
    card.setMinimumSize(new Dimension(480, 560));

    JLabel windowTitle = new JLabel("ChatAdmin  —  Sign In");
    windowTitle.setFont(ChatTheme.FONT_BODY_BOLD);
    windowTitle.setForeground(Color.WHITE);
    windowTitle.setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_MD, ChatTheme.SPACE_LG, ChatTheme.SPACE_MD, ChatTheme.SPACE_LG));
    JPanel titleBar = new JPanel(new BorderLayout());
    titleBar.setBackground(ChatTheme.SIDEBAR_BG);
    titleBar.add(windowTitle, BorderLayout.CENTER);

    JPanel form = new JPanel();
    form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
    form.setBackground(ChatTheme.SURFACE_WHITE);
    form.setBorder(BorderFactory.createEmptyBorder(ChatTheme.SPACE_LG, 34, ChatTheme.SPACE_LG, 34));

    JLabel brand = new JLabel("ChatAdmin", SwingConstants.CENTER);
    brand.setFont(new Font("SansSerif", Font.BOLD, 24));
    brand.setForeground(ChatTheme.TEXT_PRIMARY);
    brand.setAlignmentX(CENTER_ALIGNMENT);

    JLabel subtitle =
        new JLabel(
            "Sign in with administrator credentials to manage the system", SwingConstants.CENTER);
    subtitle.setFont(ChatTheme.FONT_BODY);
    subtitle.setForeground(ChatTheme.TEXT_MUTED);
    subtitle.setAlignmentX(CENTER_ALIGNMENT);

    form.add(Box.createVerticalGlue());
    form.add(brand);
    form.add(Box.createVerticalStrut(ChatTheme.SPACE_SM));
    form.add(subtitle);
    form.add(Box.createVerticalStrut(20));

    usernameField.setFont(ChatTheme.FONT_BODY.deriveFont(14f));
    usernameField.putClientProperty("JTextField.placeholderText", "Enter admin username");
    usernameField.addActionListener(event -> attemptLogin());
    form.add(createFormWrapper(createFieldLabel("Administrator Username"), 20, BorderLayout.WEST));
    form.add(Box.createVerticalStrut(ChatTheme.SPACE_XS));
    form.add(createFormWrapper(usernameField, 36, BorderLayout.CENTER));
    form.add(Box.createVerticalStrut(12));

    form.add(createFormWrapper(createFieldLabel("Password"), 20, BorderLayout.WEST));
    form.add(Box.createVerticalStrut(ChatTheme.SPACE_XS));

    JPanel passwordRow = new JPanel(new BorderLayout(6, 0));
    passwordRow.setOpaque(false);
    passwordField.setFont(ChatTheme.FONT_BODY.deriveFont(14f));
    passwordField.putClientProperty("JTextField.placeholderText", "Enter password");
    passwordField.addActionListener(event -> attemptLogin());

    toggleEchoButton.setFont(ChatTheme.FONT_SMALL);
    toggleEchoButton.setPreferredSize(new Dimension(68, 36));
    toggleEchoButton.addActionListener(event -> togglePasswordVisibility());

    passwordRow.add(passwordField, BorderLayout.CENTER);
    passwordRow.add(toggleEchoButton, BorderLayout.EAST);
    form.add(createFormWrapper(passwordRow, 36, BorderLayout.CENTER));

    feedbackLabel.setFont(ChatTheme.FONT_SMALL);
    feedbackLabel.setForeground(ChatTheme.DANGER);
    form.add(Box.createVerticalStrut(ChatTheme.SPACE_SM));
    form.add(createFormWrapper(feedbackLabel, 20, BorderLayout.CENTER));

    signInButton.setName("signInButton");
    signInButton.addActionListener(event -> attemptLogin());
    form.add(Box.createVerticalStrut(10));
    form.add(createFormWrapper(signInButton, 42, BorderLayout.CENTER));
    form.add(Box.createVerticalGlue());

    JPanel footer = new JPanel(new GridLayout(1, 1));
    footer.setBackground(ChatTheme.PRIMARY_SOFT_BG);
    JLabel footerText =
        new JLabel("ChatAdmin  •  Restricted administrator access", SwingConstants.CENTER);
    footerText.setFont(ChatTheme.FONT_SMALL);
    footerText.setForeground(ChatTheme.TEXT_SECONDARY);
    footerText.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
    footer.add(footerText);

    card.add(titleBar, BorderLayout.NORTH);
    card.add(form, BorderLayout.CENTER);
    card.add(footer, BorderLayout.SOUTH);

    JPanel centered = new JPanel(new GridBagLayout());
    centered.setOpaque(false);
    GridBagConstraints cardConstraints = new GridBagConstraints();
    cardConstraints.gridx = 0;
    cardConstraints.gridy = 0;
    cardConstraints.anchor = GridBagConstraints.CENTER;
    cardConstraints.insets = new Insets(24, 24, 24, 24);
    centered.add(card, cardConstraints);
    add(centered, BorderLayout.CENTER);
  }

  private void togglePasswordVisibility() {
    if (passwordField.getEchoChar() != (char) 0) {
      passwordField.setEchoChar((char) 0);
      toggleEchoButton.setText("Hide");
    } else {
      passwordField.setEchoChar(defaultEchoChar);
      toggleEchoButton.setText("Show");
    }
  }

  void attemptLogin() {
    String username = usernameField.getText() == null ? "" : usernameField.getText().trim();
    // Do not trim: leading/trailing spaces may be part of the password.
    String password = new String(passwordField.getPassword());

    if (username.isEmpty()) {
      showFeedback("Please enter an administrator username.", ChatTheme.DANGER);
      usernameField.requestFocusInWindow();
      return;
    }
    if (password.isEmpty()) {
      showFeedback("Please enter your password.", ChatTheme.DANGER);
      passwordField.requestFocusInWindow();
      return;
    }

    setFormEnabled(false);
    showFeedback("Connecting to server...", ChatTheme.PRIMARY);

    authController
        .authenticateAsync(username, password)
        .whenComplete(
            (result, ex) ->
                SwingUtilities.invokeLater(
                    () -> {
                      setFormEnabled(true);
                      if (ex != null) {
                        showFeedback(
                            "Unable to connect to the server: " + ex.getMessage(),
                            ChatTheme.DANGER);
                        return;
                      }

                      if (!result.success()) {
                        showFeedback(result.errorMessage(), ChatTheme.DANGER);
                        if (AdminAuthController.NOT_ADMIN_MESSAGE.equals(result.errorMessage())) {
                          JOptionPane.showMessageDialog(
                              this,
                              result.errorMessage(),
                              "Access Denied",
                              JOptionPane.ERROR_MESSAGE);
                        }
                        return;
                      }

                      passwordField.setText("");
                      showFeedback("Login successful.", ChatTheme.SUCCESS);
                      authenticatedHandler.accept(result);
                    }));
  }

  private void setFormEnabled(boolean enabled) {
    usernameField.setEnabled(enabled);
    passwordField.setEnabled(enabled);
    toggleEchoButton.setEnabled(enabled);
    signInButton.setEnabled(enabled);
    signInButton.setText(enabled ? "Sign In" : "Signing In...");
  }

  private void showFeedback(String message, Color color) {
    feedbackLabel.setText(message);
    feedbackLabel.setForeground(color);
  }

  private JPanel createFormWrapper(JComponent component, int height, String constraint) {
    setFixedSize(component, height);
    component.setAlignmentX(CENTER_ALIGNMENT);

    JPanel wrapper = new JPanel(new BorderLayout());
    wrapper.setOpaque(false);
    setFixedSize(wrapper, height);
    wrapper.setAlignmentX(CENTER_ALIGNMENT);
    wrapper.add(component, constraint);
    return wrapper;
  }

  private void setFixedSize(JComponent component, int height) {
    component.setPreferredSize(new Dimension(FORM_WIDTH, height));
    component.setMaximumSize(new Dimension(FORM_WIDTH, height));
    component.setMinimumSize(new Dimension(FORM_WIDTH, height));
  }

  private JLabel createFieldLabel(String text) {
    JLabel label = new JLabel(text);
    label.setFont(ChatTheme.FONT_BODY_BOLD);
    label.setForeground(ChatTheme.TEXT_SECONDARY);
    label.setAlignmentX(CENTER_ALIGNMENT);
    return label;
  }

  /** Extracts the display username from a successful authentication result. */
  public static String resolveUsername(AdminAuthController.AuthResult result, String fallback) {
    AdminUserInfo info = result != null ? result.adminUser() : null;
    if (info != null && info.account() != null && info.account().summary() != null) {
      return info.account().summary().username();
    }
    return fallback == null || fallback.isBlank() ? "admin" : fallback;
  }
}
