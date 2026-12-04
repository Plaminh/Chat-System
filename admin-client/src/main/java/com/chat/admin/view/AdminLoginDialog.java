package com.chat.admin.view;

import com.chat.admin.controller.AdminAuthController;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.ui.ChatTheme;
import java.awt.Dimension;
import java.awt.Frame;
import javax.swing.JDialog;
import javax.swing.WindowConstants;

/**
 * Modal dialog wrapper around {@link AdminLoginPanel} for callers that require a standalone dialog.
 */
public final class AdminLoginDialog extends JDialog {
  private boolean authenticated = false;
  private String authenticatedUsername;
  private AdminUserInfo authenticatedAdmin = null;

  public AdminLoginDialog(Frame owner) {
    this(owner, new AdminAuthController());
  }

  public AdminLoginDialog(Frame owner, AdminAuthController authController) {
    super(owner, "ChatAdmin — Sign In", true);
    ChatTheme.applyGlobalDefaults();
    setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    setMinimumSize(new Dimension(540, 620));
    setSize(540, 620);
    setResizable(false);

    AdminLoginPanel loginPanel =
        new AdminLoginPanel(
            authController,
            result -> {
              this.authenticated = true;
              this.authenticatedAdmin = result.adminUser();
              this.authenticatedUsername = AdminLoginPanel.resolveUsername(result, "admin");
              dispose();
            });
    setContentPane(loginPanel);
    setLocationRelativeTo(owner);
  }

  public boolean isAuthenticated() {
    return authenticated;
  }

  public String getAuthenticatedUsername() {
    return authenticatedUsername;
  }

  public AdminUserInfo getAuthenticatedAdmin() {
    return authenticatedAdmin;
  }
}
