package com.chat.admin.chart;

import com.chat.admin.controller.AdminAuthController;
import com.chat.admin.network.SocketClient;
import com.chat.admin.view.AdminUIComponents;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.YearRequest;
import com.chat.common.dto.statistics.MonthlyCount;
import com.chat.common.enums.ActionType;
import com.chat.common.ui.ChatTheme;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.geom.Ellipse2D;
import java.text.NumberFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.CategoryLabelPositions;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.labels.StandardCategoryItemLabelGenerator;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.LineAndShapeRenderer;
import org.jfree.data.category.DefaultCategoryDataset;

/**
 * Annual Monthly Distinct Active Users Line Chart Panel (Requirement 1.2.9 / Issue #16 / [A9]).
 *
 * <p>Renders a 12-month JFreeChart line chart showing the number of distinct users who opened the
 * application at least once in each month of the selected year using
 * {@link ActionType#ADMIN_GET_MONTHLY_ACTIVE_USERS}.
 */
public final class ActivityChartPanel extends JPanel {
  private static final String[] MONTHS = {
    "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
  };

  private final ObjectMapper mapper = new ObjectMapper();
  private final SocketClient socketClient;
  private final DefaultCategoryDataset dataset = new DefaultCategoryDataset();
  private final JComboBox<Integer> yearCombo = new JComboBox<>(ChartYears.selectableYears());
  private final JLabel annualActiveTotalLabel = new JLabel("0 monthly users");
  private final JLabel peakActivityMonthLabel = new JLabel("Aug (0)");
  private final JLabel monthlyAvgActiveLabel = new JLabel("0.00 / month");
  private final JLabel statusLabel = new JLabel(" ");
  private static final long RESPONSE_TIMEOUT_SECONDS = 5;
  private int requestSeq = 0;
  private JFreeChart lineChart;

  public ActivityChartPanel() {
    this(AdminAuthController.getSharedSocketClient());
  }

  public ActivityChartPanel(SocketClient socketClient) {
    this.socketClient = socketClient;

    setLayout(new BorderLayout(0, 10));
    setBackground(ChatTheme.SURFACE_WHITE);
    setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(ChatTheme.BORDER, 1, true),
            BorderFactory.createEmptyBorder(14, 16, 14, 16)));

    yearCombo.setFont(ChatTheme.FONT_BODY_BOLD);
    yearCombo.setSelectedItem(ChartYears.currentYear());

    add(buildHeaderRow(), BorderLayout.NORTH);
    add(buildChartCanvas(), BorderLayout.CENTER);
    add(buildMiniMetricsFooter(), BorderLayout.SOUTH);

    yearCombo.addActionListener(
        e -> {
          Integer selected = (Integer) yearCombo.getSelectedItem();
          if (selected != null) {
            updateChartForYear(selected);
          }
        });

    updateChartForYear(ChartYears.currentYear());
  }

  /** Updates the selected year and refreshes the 12-month active users dataset. */
  public void setSelectedYear(int year) {
    boolean listed = false;
    for (int i = 0; i < yearCombo.getItemCount(); i++) {
      listed |= yearCombo.getItemAt(i) == year;
    }
    if (!listed) {
      yearCombo.addItem(year);
    }
    // Selecting an item always fires the combo listener, which reloads the chart once.
    yearCombo.setSelectedItem(year);
  }

  public int getSelectedYear() {
    Integer y = (Integer) yearCombo.getSelectedItem();
    return y != null ? y : ChartYears.currentYear();
  }

  public void refreshChart() {
    Integer selected = (Integer) yearCombo.getSelectedItem();
    if (selected != null) {
      updateChartForYear(selected);
    }
  }

  private JPanel buildHeaderRow() {
    JPanel header = new JPanel(new BorderLayout(10, 0));
    header.setOpaque(false);

    JPanel titleBox = new JPanel(new GridLayout(2, 1, 0, 2));
    titleBox.setOpaque(false);
    JLabel title = new JLabel("Distinct Active Users");
    title.setFont(ChatTheme.FONT_SUBTITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    JLabel subtitle = new JLabel("Users with at least one app open in each calendar month");
    subtitle.setFont(ChatTheme.FONT_SMALL);
    subtitle.setForeground(ChatTheme.TEXT_MUTED);
    titleBox.add(title);
    titleBox.add(subtitle);

    JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
    controls.setOpaque(false);
    JLabel yearLbl = new JLabel("Year:");
    yearLbl.setFont(ChatTheme.FONT_BODY_BOLD);
    yearLbl.setForeground(ChatTheme.TEXT_SECONDARY);

    JButton refreshBtn = ChatTheme.createSecondaryButton("Refresh");
    refreshBtn.setFont(ChatTheme.FONT_SMALL);
    refreshBtn.setToolTipText("Reload activity data from the server");
    refreshBtn.addActionListener(e -> refreshChart());

    controls.add(yearLbl);
    controls.add(yearCombo);
    controls.add(refreshBtn);

    header.add(titleBox, BorderLayout.CENTER);
    header.add(controls, BorderLayout.EAST);
    return header;
  }

  private ChartPanel buildChartCanvas() {
    lineChart =
        ChartFactory.createLineChart(
            null,
            "Month of Year",
            "Distinct Active Users",
            dataset,
            PlotOrientation.VERTICAL,
            false,
            true,
            false);
    lineChart.setBackgroundPaint(ChatTheme.SURFACE_WHITE);

    CategoryPlot plot = lineChart.getCategoryPlot();
    plot.setBackgroundPaint(new Color(0xF8FAFC));
    plot.setOutlineVisible(false);
    plot.setRangeGridlinePaint(new Color(0xCBD5E1));
    plot.setRangeGridlineStroke(new BasicStroke(1.0f));
    plot.setDomainGridlinesVisible(true);
    plot.setDomainGridlinePaint(new Color(0xE2E8F0));

    CategoryAxis domainAxis = plot.getDomainAxis();
    domainAxis.setLabelFont(ChatTheme.FONT_BODY_BOLD);
    domainAxis.setLabelPaint(ChatTheme.TEXT_SECONDARY);
    domainAxis.setTickLabelFont(ChatTheme.FONT_SMALL);
    domainAxis.setTickLabelPaint(ChatTheme.TEXT_PRIMARY);
    domainAxis.setCategoryLabelPositions(CategoryLabelPositions.UP_45);

    NumberAxis rangeAxis = (NumberAxis) plot.getRangeAxis();
    rangeAxis.setStandardTickUnits(NumberAxis.createIntegerTickUnits());
    rangeAxis.setLabelFont(ChatTheme.FONT_BODY_BOLD);
    rangeAxis.setLabelPaint(ChatTheme.TEXT_SECONDARY);
    rangeAxis.setTickLabelFont(ChatTheme.FONT_SMALL);
    rangeAxis.setTickLabelPaint(ChatTheme.TEXT_SECONDARY);
    rangeAxis.setUpperMargin(0.18);

    LineAndShapeRenderer renderer = new LineAndShapeRenderer(true, true);
    renderer.setSeriesPaint(0, new Color(0x10B981));
    renderer.setSeriesStroke(
        0, new BasicStroke(3.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    renderer.setSeriesShape(0, new Ellipse2D.Double(-4.5, -4.5, 9.0, 9.0));
    renderer.setUseFillPaint(true);
    renderer.setSeriesFillPaint(0, Color.WHITE);
    renderer.setDefaultItemLabelGenerator(
        new StandardCategoryItemLabelGenerator("{2}", NumberFormat.getIntegerInstance()));
    renderer.setDefaultItemLabelFont(ChatTheme.FONT_BADGE);
    renderer.setDefaultItemLabelPaint(ChatTheme.TEXT_PRIMARY);
    renderer.setDefaultItemLabelsVisible(true);
    plot.setRenderer(renderer);

    ChartPanel chartPanel = new ChartPanel(lineChart);
    chartPanel.setPreferredSize(new Dimension(480, 320));
    chartPanel.setMinimumDrawWidth(200);
    chartPanel.setMinimumDrawHeight(150);
    chartPanel.setMaximumDrawWidth(2000);
    chartPanel.setMaximumDrawHeight(1500);
    chartPanel.setBackground(ChatTheme.SURFACE_WHITE);
    chartPanel.setPopupMenu(null);
    chartPanel.setDomainZoomable(false);
    chartPanel.setRangeZoomable(false);
    return chartPanel;
  }

  private JPanel buildMiniMetricsFooter() {
    JPanel row = new JPanel(new GridLayout(1, 3, 10, 0));
    row.setOpaque(false);
    row.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, ChatTheme.BORDER),
            BorderFactory.createEmptyBorder(10, 4, 0, 4)));

    row.add(
        createStatPill(
            "Sum of Monthly Users:", annualActiveTotalLabel, ChatTheme.SUCCESS_DOT));
    row.add(createStatPill("Peak Month:", peakActivityMonthLabel, new Color(0x0D9488)));
    row.add(createStatPill("Monthly Avg:", monthlyAvgActiveLabel, ChatTheme.TEXT_PRIMARY));
    statusLabel.setFont(ChatTheme.FONT_SMALL);
    statusLabel.setForeground(ChatTheme.DANGER_TEXT);
    JPanel footer = new JPanel(new BorderLayout(0, 6));
    footer.setOpaque(false);
    footer.add(row, BorderLayout.CENTER);
    footer.add(statusLabel, BorderLayout.SOUTH);
    return footer;
  }

  private JPanel createStatPill(String labelText, JLabel valueLabel, Color valueColor) {
    JPanel pill = new JPanel(new GridLayout(2, 1, 0, 2));
    pill.setOpaque(false);
    JLabel title = new JLabel(labelText);
    title.setFont(ChatTheme.FONT_SMALL);
    title.setForeground(ChatTheme.TEXT_MUTED);
    valueLabel.setFont(ChatTheme.FONT_BODY_BOLD);
    valueLabel.setForeground(valueColor);
    pill.add(title);
    pill.add(valueLabel);
    return pill;
  }

  public void updateChartForYear(int year) {
    int seq = ++requestSeq; // a late response to an older year is ignored
    if (socketClient == null || !socketClient.isConnected()) {
      showError("Not connected to the server.");
      return;
    }
    socketClient
        .sendAsync(ActionType.ADMIN_GET_MONTHLY_ACTIVE_USERS, new YearRequest(year))
        .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .whenComplete(
            (response, ex) ->
                SwingUtilities.invokeLater(
                    () -> {
                      if (seq != requestSeq) {
                        return;
                      }
                      if (ex != null) {
                        showError("The server did not respond. Please try again.");
                        return;
                      }
                      List<MonthlyCount> list = readCounts(response);
                      if (list == null) {
                        showError("Could not load active users: " + failureReason(response));
                        return;
                      }
                      populateFromMonthlyCounts(year, list);
                    }));
  }

  private List<MonthlyCount> readCounts(ResponseEnvelope response) {
    if (response == null || !response.success() || response.data() == null) {
      return null;
    }
    try {
      return mapper.readValue(mapper.treeAsTokens(response.data()), new TypeReference<>() {});
    } catch (Exception ex) {
      return null;
    }
  }

  private static String failureReason(ResponseEnvelope response) {
    if (response == null) {
      return "no response";
    }
    if (response.success()) {
      return "the server returned data that could not be read";
    }
    return response.message() != null ? response.message() : String.valueOf(response.errorCode());
  }

  /** Shows an error and an empty chart; no sample figures are shown in place of real ones. */
  private void showError(String message) {
    dataset.clear();
    annualActiveTotalLabel.setText("—");
    peakActivityMonthLabel.setText("—");
    monthlyAvgActiveLabel.setText("—");
    statusLabel.setText(message);
  }

  public void populateFromMonthlyCounts(int year, List<MonthlyCount> list) {
    int[] values = new int[12];
    if (list != null) {
      for (MonthlyCount mc : list) {
        int m = mc.month();
        if (m >= 1 && m <= 12) {
          values[m - 1] = (int) mc.count();
        }
      }
    }
    renderDataset(year, values);
    statusLabel.setText(" ");
  }

  private void renderDataset(int year, int[] values) {
    dataset.clear();
    int total = 0;
    int maxVal = -1;
    int maxMonthIdx = 0;

    for (int i = 0; i < MONTHS.length && i < values.length; i++) {
      dataset.addValue(values[i], "Distinct Active Users (" + year + ")", MONTHS[i]);
      total += values[i];
      if (values[i] > maxVal) {
        maxVal = values[i];
        maxMonthIdx = i;
      }
    }

    annualActiveTotalLabel.setText(NumberFormat.getIntegerInstance().format(total));
    peakActivityMonthLabel.setText(total == 0 ? "—" : MONTHS[maxMonthIdx] + " (" + maxVal + ")");
    monthlyAvgActiveLabel.setText(
        AdminUIComponents.formatAverageHalfUp(total, values.length) + " users");
  }

  public DefaultCategoryDataset getDataset() {
    return dataset;
  }

  public JLabel getAnnualActiveTotalLabel() {
    return annualActiveTotalLabel;
  }

  public JLabel getPeakActivityMonthLabel() {
    return peakActivityMonthLabel;
  }

  public JLabel getMonthlyAvgActiveLabel() {
    return monthlyAvgActiveLabel;
  }

  String getStatusText() {
    return statusLabel.getText();
  }
}
