package com.chat.admin;

import com.chat.admin.controller.AdminAuthController;
import com.chat.admin.network.SocketClient;
import com.chat.admin.view.AdminLoginPanel;
import com.chat.admin.view.AdminMainFrame;
import com.chat.common.ui.ChatTheme;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.TimeUnit;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

/** Entry point for the Admin Desktop Client application. */
public final class AdminApplication {
  private static final String WINDOW_TITLE = "Chat System - Admin Client";

  private AdminApplication() {}

  public static void main(String[] args) {
    FlatLightLaf.setup();
    ChatTheme.applyGlobalDefaults();
    SwingUtilities.invokeLater(AdminApplication::showWindow);
  }

  private static void showWindow() {
    JFrame frame = new JFrame(WINDOW_TITLE);
    frame.setMinimumSize(new Dimension(1120, 720));
    frame.setSize(1280, 800);
    frame.setLocationRelativeTo(null);
    frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
    frame.addWindowListener(
        new WindowAdapter() {
          @Override
          public void windowClosing(WindowEvent event) {
            SocketClient socketClient = AdminAuthController.getSharedSocketClient();
            if (socketClient.isConnected()) {
              new AdminAuthController(socketClient)
                  .logoutAsync()
                  .orTimeout(2, TimeUnit.SECONDS)
                  .whenComplete(
                      (response, error) -> {
                        socketClient.close();
                        SwingUtilities.invokeLater(
                            () -> {
                              frame.dispose();
                              System.exit(0);
                            });
                      });
            } else {
              frame.dispose();
              System.exit(0);
            }
          }
        });

    showLogin(frame);
    frame.setVisible(true);
  }

  private static void showLogin(JFrame frame) {
    AdminLoginPanel loginPanel =
        new AdminLoginPanel(
            result -> {
              String username = AdminLoginPanel.resolveUsername(result, "admin");
              showWorkspace(frame, username);
            });
    frame.setContentPane(loginPanel);
    frame.setTitle(WINDOW_TITLE);
    frame.revalidate();
    frame.repaint();
  }

  private static void showWorkspace(JFrame frame, String adminUsername) {
    AdminMainFrame workspace = new AdminMainFrame(adminUsername);
    workspace.setSignOutHandler(() -> showLogin(frame));
    frame.setContentPane(workspace);
    frame.setTitle(WINDOW_TITLE);
    frame.revalidate();
    frame.repaint();
  }
}
