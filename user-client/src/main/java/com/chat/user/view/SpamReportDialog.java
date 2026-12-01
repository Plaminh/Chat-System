package com.chat.user.view;

import com.chat.common.ui.ChatTheme;
import com.chat.common.dto.admin.SpamReportInfo;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;

public final class SpamReportDialog extends JPanel {
  @FunctionalInterface
  interface ReportHandler {
    CompletableFuture<SpamReportInfo> submit(long reportedUserId, String reason);
  }

  private final long reportedUserId;
  private final String username;
  private final String fullName;
  private final ReportHandler reportHandler;
  private final JTextArea reasonField = new JTextArea(5, 36);
  private final JLabel feedbackLabel = new JLabel(" ", SwingConstants.LEFT);
  private final JButton submitButton = ChatTheme.createPrimaryButton("Submit Report");
  private JDialog dialog;
  private boolean reportSubmitted;

  public SpamReportDialog(
      long reportedUserId, String username, String fullName, ReportHandler reportHandler) {
    super(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    if (reportedUserId <= 0) {
      throw new IllegalArgumentException("reportedUserId must be positive");
    }
    this.reportedUserId = reportedUserId;
    this.username = Objects.requireNonNull(username, "username");
    this.fullName = Objects.requireNonNull(fullName, "fullName");
    this.reportHandler = Objects.requireNonNull(reportHandler, "reportHandler");
    buildContent();
  }

  public JDialog createDialog(Window owner) {
    dialog = new JDialog(owner, "Report Account", JDialog.ModalityType.APPLICATION_MODAL);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    dialog.setContentPane(this);
    dialog.pack();
    dialog.setMinimumSize(new Dimension(560, 420));
    dialog.setSize(560, 460);
    dialog.setLocationRelativeTo(owner);
    return dialog;
  }

  JTextArea getReasonField() {
    return reasonField;
  }

  JLabel getFeedbackLabel() {
    return feedbackLabel;
  }

  boolean isReportSubmitted() {
    return reportSubmitted;
  }

  void submitReport() {
    String reason = reasonField.getText().trim();
    if (reason.isEmpty()) {
      showFeedback("Enter a reason for the report before continuing.", ChatTheme.DANGER);
      return;
    }
    submitButton.setEnabled(false);
    showFeedback("Submitting report...", ChatTheme.TEXT_MUTED);
    try {
      reportHandler
          .submit(reportedUserId, reason)
          .whenComplete(
              (report, error) ->
                  javax.swing.SwingUtilities.invokeLater(
                      () -> {
                        if (error != null) {
                          submitButton.setEnabled(true);
                          showFeedback(errorMessage(error), ChatTheme.DANGER);
                        } else if (report == null) {
                          submitButton.setEnabled(true);
                          showFeedback("The server returned no report details.", ChatTheme.DANGER);
                        } else {
                          reportSubmitted = true;
                          showFeedback(
                              "Report #" + report.spamReportId() + " submitted successfully.",
                              ChatTheme.SUCCESS);
                        }
                      }));
    } catch (RuntimeException error) {
      submitButton.setEnabled(true);
      showFeedback(errorMessage(error), ChatTheme.DANGER);
    }
  }

  private void buildContent() {
    setBackground(ChatTheme.SURFACE_WHITE);
    setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_LG, ChatTheme.SPACE_LG, ChatTheme.SPACE_MD, ChatTheme.SPACE_LG));
    JLabel title = new JLabel("Report Conversation", SwingConstants.CENTER);
    title.setFont(ChatTheme.FONT_TITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    JLabel target =
        new JLabel(
            "Reported account: "
                + fullName
                + "  •  @"
                + username);
    target.setFont(ChatTheme.FONT_BODY_BOLD);
    target.setForeground(ChatTheme.TEXT_SECONDARY);
    JLabel reasonLabel = new JLabel("Reason for report");
    reasonLabel.setFont(ChatTheme.FONT_BODY_BOLD);
    reasonLabel.setForeground(ChatTheme.TEXT_SECONDARY);
    reasonField.setFont(ChatTheme.FONT_BODY);
    reasonField.setLineWrap(true);
    reasonField.setWrapStyleWord(true);
    reasonField.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(ChatTheme.BORDER),
        BorderFactory.createEmptyBorder(ChatTheme.SPACE_SM, ChatTheme.SPACE_SM,
            ChatTheme.SPACE_SM, ChatTheme.SPACE_SM)));

    JPanel form = new JPanel(new BorderLayout(ChatTheme.SPACE_SM, ChatTheme.SPACE_SM));
    form.setOpaque(false);
    form.add(target, BorderLayout.NORTH);
    JPanel reasonGroup = new JPanel(new BorderLayout(ChatTheme.SPACE_XS, ChatTheme.SPACE_XS));
    reasonGroup.setOpaque(false);
    reasonGroup.add(reasonLabel, BorderLayout.NORTH);
    reasonGroup.add(new JScrollPane(reasonField), BorderLayout.CENTER);
    form.add(reasonGroup, BorderLayout.CENTER);

    feedbackLabel.setFont(ChatTheme.FONT_SMALL);
    feedbackLabel.setForeground(ChatTheme.DANGER);
    JButton cancel = ChatTheme.createSecondaryButton("Cancel");
    cancel.addActionListener(event -> closeDialog());
    submitButton.addActionListener(event -> submitReport());
    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
    actions.setOpaque(false);
    actions.add(feedbackLabel);
    actions.add(cancel);
    actions.add(submitButton);

    JPanel content = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    content.setOpaque(false);
    content.add(title, BorderLayout.NORTH);
    content.add(form, BorderLayout.CENTER);
    content.add(actions, BorderLayout.SOUTH);
    add(content, BorderLayout.CENTER);
  }

  private void closeDialog() {
    if (dialog != null) {
      dialog.dispose();
    }
  }

  private void showFeedback(String message, Color color) {
    feedbackLabel.setText(message);
    feedbackLabel.setForeground(color);
  }

  private static String errorMessage(Throwable error) {
    Throwable cause = error;
    while (cause instanceof CompletionException && cause.getCause() != null) {
      cause = cause.getCause();
    }
    return cause.getMessage() == null ? "The report could not be submitted." : cause.getMessage();
  }
}
