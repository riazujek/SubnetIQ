package com.example.subnetiq;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import java.util.ArrayList;
import java.util.List;

public class TopologyActivity extends AppCompatActivity {

    private static class TopologyScenario {
        final int id;
        final String baseCidr;
        final int[] requiredHosts;

        TopologyScenario(int id, String baseCidr, int lanA, int lanB, int lanC) {
            this.id = id;
            this.baseCidr = baseCidr;
            this.requiredHosts = new int[]{lanA, lanB, lanC};
        }
    }

    private static final TopologyScenario[] SCENARIOS = {
            new TopologyScenario(1, "192.168.1.0/24", 50, 25, 10),
            new TopologyScenario(2, "10.0.0.0/24", 50, 12, 6),
            new TopologyScenario(3, "172.16.10.0/24", 100, 50, 20),
            new TopologyScenario(4, "192.168.50.0/24", 60, 28, 12),
            new TopologyScenario(5, "10.10.10.0/24", 25, 14, 6)
    };

    private static final String[] LAN_NAMES = {"LAN A", "LAN B", "LAN C"};

    private DatabaseHelper dbHelper;
    private BottomNavigationView bottomNav;
    private ScrollView scrollView;
    private TopologyDiagramView topologyDiagram;

    private TextView tvScenarioBadge;
    private TextView tvScenarioSolvedBadge;
    private TextView tvScenarioBase;
    private TextView tvScenarioRequirements;

    private final MaterialCardView[] lanCards = new MaterialCardView[3];
    private final View[] lanDots = new View[3];
    private final TextView[] lanLabels = new TextView[3];
    private final EditText[] lanInputs = new EditText[3];
    private final TextView[] lanStatuses = new TextView[3];
    private final TextView[] lanRanges = new TextView[3];

    private MaterialCardView cardDiagnostic;
    private TextView tvDiagnosticTitle;
    private TextView tvDiagnosticMessage;

    private int currentScenarioIndex = 0;
    private boolean suppressTextReset = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_topology);

        dbHelper = new DatabaseHelper(this);

        View rootView = findViewById(R.id.topologyRoot);
        bottomNav = findViewById(R.id.bottom_navigation);
        WindowInsetsHelper.applyEdgeToEdgeInsets(this, rootView, bottomNav);
        WindowInsetsHelper.setupBottomNavigation(this, bottomNav, R.id.nav_topology);

        bindViews();
        loadScenario(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        WindowInsetsHelper.syncSelectedTab(bottomNav, R.id.nav_topology);
        refreshSolvedBadge();
    }

    private void bindViews() {
        scrollView = findViewById(R.id.topologyScrollView);
        topologyDiagram = findViewById(R.id.topologyDiagram);
        tvScenarioBadge = findViewById(R.id.tvScenarioBadge);
        tvScenarioSolvedBadge = findViewById(R.id.tvScenarioSolvedBadge);
        tvScenarioBase = findViewById(R.id.tvScenarioBase);
        tvScenarioRequirements = findViewById(R.id.tvScenarioRequirements);

        cardDiagnostic = findViewById(R.id.cardDiagnostic);
        tvDiagnosticTitle = findViewById(R.id.tvDiagnosticTitle);
        tvDiagnosticMessage = findViewById(R.id.tvDiagnosticMessage);

        int[] cardIds = {R.id.cardLan0, R.id.cardLan1, R.id.cardLan2};
        int[] dotIds = {R.id.dotLan0, R.id.dotLan1, R.id.dotLan2};
        int[] labelIds = {R.id.tvLanLabel0, R.id.tvLanLabel1, R.id.tvLanLabel2};
        int[] inputIds = {R.id.etLan0, R.id.etLan1, R.id.etLan2};
        int[] statusIds = {R.id.tvLanStatus0, R.id.tvLanStatus1, R.id.tvLanStatus2};
        int[] rangeIds = {R.id.tvLanRange0, R.id.tvLanRange1, R.id.tvLanRange2};

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            lanCards[i] = findViewById(cardIds[i]);
            lanDots[i] = findViewById(dotIds[i]);
            lanLabels[i] = findViewById(labelIds[i]);
            lanInputs[i] = findViewById(inputIds[i]);
            lanStatuses[i] = findViewById(statusIds[i]);
            lanRanges[i] = findViewById(rangeIds[i]);

            lanCards[i].setOnClickListener(v -> lanInputs[idx].requestFocus());

            lanInputs[i].setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus && lanStatuses[idx].getText().length() == 0) {
                    lanCards[idx].setStrokeColor(ContextCompat.getColor(this, R.color.accent_cyan));
                } else if (!hasFocus && lanStatuses[idx].getText().length() == 0) {
                    lanCards[idx].setStrokeColor(ContextCompat.getColor(this, R.color.stroke_grid_gray));
                }
            });

            lanInputs[i].addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable s) {
                    if (suppressTextReset) return;
                    if (cardDiagnostic.getVisibility() == View.VISIBLE) {
                        cardDiagnostic.setVisibility(View.GONE);
                        for (int k = 0; k < 3; k++) {
                            resetSingleLanVisual(k, k == idx && lanInputs[k].hasFocus());
                        }
                    } else {
                        resetSingleLanVisual(idx, lanInputs[idx].hasFocus());
                    }
                }
            });

            if (i == 2) {
                lanInputs[i].setOnEditorActionListener((v, actionId, event) -> {
                    if (actionId == EditorInfo.IME_ACTION_DONE) {
                        verifyNetwork();
                        return true;
                    }
                    return false;
                });
            }
        }

        topologyDiagram.setOnNodeClickListener(lanIndex -> {
            if (lanIndex >= 0 && lanIndex < 3) {
                lanInputs[lanIndex].requestFocus();
                scrollView.post(() -> scrollView.smoothScrollTo(0, lanCards[lanIndex].getTop()));
            }
        });

        MaterialButton btnNewScenario = findViewById(R.id.btnNewScenario);
        btnNewScenario.setOnClickListener(v -> {
            int nextIndex = (currentScenarioIndex + 1) % SCENARIOS.length;
            loadScenario(nextIndex);
        });

        MaterialButton btnVerify = findViewById(R.id.btnVerifyNetwork);
        btnVerify.setOnClickListener(v -> verifyNetwork());
    }

    private void loadScenario(int index) {
        currentScenarioIndex = index;
        TopologyScenario scenario = SCENARIOS[index];

        tvScenarioBadge.setText("SCENARIO " + (index + 1) + "/" + SCENARIOS.length);
        tvScenarioBase.setText("Base: " + scenario.baseCidr);
        tvScenarioRequirements.setText(
                "LAN A \u2192 " + scenario.requiredHosts[0] + " hosts, " +
                "LAN B \u2192 " + scenario.requiredHosts[1] + " hosts, " +
                "LAN C \u2192 " + scenario.requiredHosts[2] + " hosts (incl. gateway)");

        topologyDiagram.setScenarioInfo(scenario.baseCidr, scenario.requiredHosts);

        String basePrefixHint = scenario.baseCidr.substring(0, scenario.baseCidr.lastIndexOf('.') + 1);
        suppressTextReset = true;
        for (int i = 0; i < 3; i++) {
            lanLabels[i].setText(LAN_NAMES[i] + " (" + scenario.requiredHosts[i] + "h)");
            lanInputs[i].setText("");
            lanInputs[i].setHint(basePrefixHint + "x/cidr");
            resetSingleLanVisual(i, false);
        }
        suppressTextReset = false;

        cardDiagnostic.setVisibility(View.GONE);
        refreshSolvedBadge();
    }

    private void refreshSolvedBadge() {
        TopologyScenario scenario = SCENARIOS[currentScenarioIndex];
        boolean solved = dbHelper.isTopologyScenarioCompleted(scenario.id);
        tvScenarioSolvedBadge.setVisibility(solved ? View.VISIBLE : View.GONE);
    }

    private void resetSingleLanVisual(int index, boolean focused) {
        int cardBg = ContextCompat.getColor(this, R.color.surface_card);
        int border = ContextCompat.getColor(this, focused ? R.color.accent_cyan : R.color.stroke_grid_gray);
        int gray = ContextCompat.getColor(this, R.color.text_secondary_gray);

        lanCards[index].setCardBackgroundColor(cardBg);
        lanCards[index].setStrokeColor(border);
        lanDots[index].setBackgroundColor(focused ? ContextCompat.getColor(this, R.color.accent_cyan) : gray);
        lanStatuses[index].setText("");
        lanRanges[index].setVisibility(View.GONE);

        String currentText = lanInputs[index].getText().toString().trim();
        SubnetEngine.ParsedSubnet quickParse = SubnetEngine.parseCidrNotation(currentText);
        String diagramTag = (quickParse != null) ? ("/" + quickParse.cidr) : "Unset";
        topologyDiagram.setLanStatus(index, TopologyDiagramView.STATE_UNSET, diagramTag);
    }

    private void hideSoftKeyboard() {
        View focused = getCurrentFocus();
        if (focused != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
            }
            focused.clearFocus();
        }
    }

    private void verifyNetwork() {
        hideSoftKeyboard();
        TopologyScenario scenario = SCENARIOS[currentScenarioIndex];
        SubnetEngine.ParsedSubnet baseSubnet = SubnetEngine.parseCidrNotation(scenario.baseCidr);
        if (baseSubnet == null) return;

        SubnetEngine.ParsedSubnet[] parsed = new SubnetEngine.ParsedSubnet[3];
        boolean[] lanHasError = {false, false, false};
        List<String> diagnostics = new ArrayList<>();

        // Step 1: Parse and validate format, alignment, pool containment, and minimum host count
        for (int i = 0; i < 3; i++) {
            String raw = lanInputs[i].getText().toString().trim();
            if (raw.isEmpty()) {
                lanHasError[i] = true;
                int recCidr = SubnetEngine.getRecommendedCidrForHosts(scenario.requiredHosts[i]);
                diagnostics.add("• " + LAN_NAMES[i] + ": Subnet assignment is empty. Enter a non-overlapping /"
                        + recCidr + " (or larger) subnet inside " + scenario.baseCidr + ".");
                continue;
            }

            SubnetEngine.ParsedSubnet sub = SubnetEngine.parseCidrNotation(raw);
            if (sub == null) {
                lanHasError[i] = true;
                diagnostics.add("• " + LAN_NAMES[i] + ": \"" + raw
                        + "\" is invalid. Use dotted IPv4/CIDR format (e.g., 192.168.1.0/26).");
                continue;
            }

            parsed[i] = sub;

            if (!sub.aligned) {
                lanHasError[i] = true;
                diagnostics.add("• " + LAN_NAMES[i] + ": " + raw
                        + " is not a valid network boundary. For /" + sub.cidr
                        + ", the network ID is " + sub.getNetworkString() + "/" + sub.cidr + ".");
            }

            if (!SubnetEngine.isSubnetWithinBase(sub, baseSubnet)) {
                lanHasError[i] = true;
                diagnostics.add("• " + LAN_NAMES[i] + ": " + sub.getNetworkString() + "/" + sub.cidr
                        + " falls outside the base pool " + scenario.baseCidr + ".");
            }

            int needed = scenario.requiredHosts[i];
            if (sub.usableHosts < needed) {
                lanHasError[i] = true;
                int recommendedCidr = SubnetEngine.getRecommendedCidrForHosts(needed);
                diagnostics.add("• " + LAN_NAMES[i] + ": /" + sub.cidr + " provides only "
                        + sub.usableHosts + " usable IPs, but " + LAN_NAMES[i]
                        + " requires at least " + needed + " hosts (incl. gateway; use /" + recommendedCidr + " or larger).");
            }
        }

        // Step 2: 32-bit bitwise pairwise IP overlap detection
        for (int i = 0; i < 3; i++) {
            if (parsed[i] == null) continue;
            for (int j = i + 1; j < 3; j++) {
                if (parsed[j] == null) continue;
                if (SubnetEngine.subnetsOverlap(
                        parsed[i].networkLong, parsed[i].maskLong,
                        parsed[j].networkLong, parsed[j].maskLong)) {
                    lanHasError[i] = true;
                    lanHasError[j] = true;
                    diagnostics.add("• IP Overlap: " + LAN_NAMES[i] + " (" + parsed[i].getRangeSummary()
                            + ") overlaps with " + LAN_NAMES[j] + " (" + parsed[j].getRangeSummary()
                            + "). Shift one subnet past the other's broadcast address.");
                }
            }
        }

        // Step 3: Apply visual state to diagram nodes and input rows
        int green = ContextCompat.getColor(this, R.color.status_correct_green);
        int greenBg = ContextCompat.getColor(this, R.color.status_correct_bg);
        int red = ContextCompat.getColor(this, R.color.status_error_red);
        int redBg = ContextCompat.getColor(this, R.color.status_error_bg);

        boolean allValid = true;
        for (int i = 0; i < 3; i++) {
            boolean valid = !lanHasError[i] && parsed[i] != null;
            if (!valid) allValid = false;

            int color = valid ? green : red;
            int bg = valid ? greenBg : redBg;

            lanCards[i].setCardBackgroundColor(bg);
            lanCards[i].setStrokeColor(color);
            lanDots[i].setBackgroundColor(color);
            lanStatuses[i].setText(valid ? "✓" : "✕");
            lanStatuses[i].setTextColor(color);

            if (parsed[i] != null) {
                lanRanges[i].setVisibility(View.VISIBLE);
                lanRanges[i].setText(parsed[i].getRangeSummary() + "  (" + parsed[i].usableHosts + " usable hosts)");
                lanRanges[i].setTextColor(valid ? green : red);
                topologyDiagram.setLanStatus(
                        i,
                        valid ? TopologyDiagramView.STATE_VALID : TopologyDiagramView.STATE_ERROR,
                        "/" + parsed[i].cidr);
            } else {
                lanRanges[i].setVisibility(View.GONE);
                topologyDiagram.setLanStatus(i, TopologyDiagramView.STATE_ERROR, "Invalid");
            }
        }

        // Step 4: Populate Diagnostic / Success Box and save completion to SQLite when valid
        cardDiagnostic.setVisibility(View.VISIBLE);
        if (allValid) {
            dbHelper.recordTopologyCompletion(scenario.id);
            refreshSolvedBadge();

            cardDiagnostic.setCardBackgroundColor(greenBg);
            cardDiagnostic.setStrokeColor(green);
            tvDiagnosticTitle.setText("✓ NETWORK VERIFIED — ZERO CONFLICTS");
            tvDiagnosticTitle.setTextColor(green);
            tvDiagnosticMessage.setText(
                    "All 3 LANs meet host requirements inside " + scenario.baseCidr
                            + " with zero IP overlap. Completion saved locally ("
                            + dbHelper.getCompletedTopologyCount() + "/" + SCENARIOS.length + " scenarios solved).");
        } else {
            cardDiagnostic.setCardBackgroundColor(redBg);
            cardDiagnostic.setStrokeColor(red);
            tvDiagnosticTitle.setText("✕ DIAGNOSTIC REPORT — ADJUST & RE-VERIFY");
            tvDiagnosticTitle.setTextColor(red);

            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < diagnostics.size(); i++) {
                if (i > 0) sb.append("\n");
                sb.append(diagnostics.get(i));
            }
            tvDiagnosticMessage.setText(sb.toString());
        }

        // smoothScrollTo() (unlike fullScroll) does not refocus an EditText after hiding the keyboard.
        scrollView.post(() -> scrollView.smoothScrollTo(0, cardDiagnostic.getBottom()));
    }
}
