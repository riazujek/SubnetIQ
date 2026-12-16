package com.example.subnetiq;

import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import java.text.NumberFormat;
import java.util.Locale;

public class StudyActivity extends AppCompatActivity {

    private static final int[] BIT_WEIGHTS = {128, 64, 32, 16, 8, 4, 2, 1};
    private static final int CHEATSHEET_MIN_CIDR = 24;
    private static final int CHEATSHEET_MAX_CIDR = 30;

    // Default to 255.255.255.192 (/26) with 4th octet selected
    private final int[] octets = {255, 255, 255, 192};
    private int selectedOctet = 3;

    private final MaterialCardView[] octetCards = new MaterialCardView[4];
    private final TextView[] octetLabels = new TextView[4];
    private final TextView[] octetValues = new TextView[4];
    private final TextView[] octetBinaries = new TextView[4];

    private final MaterialCardView[] bitCards = new MaterialCardView[8];
    private final TextView[] bitWeights = new TextView[8];
    private final TextView[] bitStates = new TextView[8];

    private final LinearLayout[] cheatsheetRows = new LinearLayout[CHEATSHEET_MAX_CIDR - CHEATSHEET_MIN_CIDR + 1];
    private final TextView[][] cheatsheetCells = new TextView[CHEATSHEET_MAX_CIDR - CHEATSHEET_MIN_CIDR + 1][4];

    private MaterialCardView cardLiveOutput;
    private TextView tvBitGridTitle;
    private TextView tvLiveMaskOutput;
    private TextView tvLiveCidrBadge;
    private TextView tvLiveMaskSubtext;
    private TextView tvBlockSizeValue;
    private TextView tvUsableHostsValue;
    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_study);

        View rootView = findViewById(R.id.studyRoot);
        bottomNav = findViewById(R.id.bottom_navigation);
        WindowInsetsHelper.applyEdgeToEdgeInsets(this, rootView, bottomNav);
        WindowInsetsHelper.setupBottomNavigation(this, bottomNav, R.id.nav_study);

        bindViews();
        buildCheatsheetRows();
        refreshAllUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        WindowInsetsHelper.syncSelectedTab(bottomNav, R.id.nav_study);
    }

    private void bindViews() {
        cardLiveOutput = findViewById(R.id.cardLiveOutput);
        tvBitGridTitle = findViewById(R.id.tvBitGridTitle);
        tvLiveMaskOutput = findViewById(R.id.tvLiveMaskOutput);
        tvLiveCidrBadge = findViewById(R.id.tvLiveCidrBadge);
        tvLiveMaskSubtext = findViewById(R.id.tvLiveMaskSubtext);
        tvBlockSizeValue = findViewById(R.id.tvBlockSizeValue);
        tvUsableHostsValue = findViewById(R.id.tvUsableHostsValue);

        int[] octetCardIds = {R.id.cardOctet0, R.id.cardOctet1, R.id.cardOctet2, R.id.cardOctet3};
        int[] octetLabelIds = {R.id.tvOctetLabel0, R.id.tvOctetLabel1, R.id.tvOctetLabel2, R.id.tvOctetLabel3};
        int[] octetValIds = {R.id.tvOctetVal0, R.id.tvOctetVal1, R.id.tvOctetVal2, R.id.tvOctetVal3};
        int[] octetBinIds = {R.id.tvOctetBin0, R.id.tvOctetBin1, R.id.tvOctetBin2, R.id.tvOctetBin3};

        for (int i = 0; i < 4; i++) {
            final int index = i;
            octetCards[i] = findViewById(octetCardIds[i]);
            octetLabels[i] = findViewById(octetLabelIds[i]);
            octetValues[i] = findViewById(octetValIds[i]);
            octetBinaries[i] = findViewById(octetBinIds[i]);
            octetCards[i].setOnClickListener(v -> {
                selectedOctet = index;
                refreshAllUi();
            });
        }

        int[] bitCardIds = {
                R.id.cardBit0, R.id.cardBit1, R.id.cardBit2, R.id.cardBit3,
                R.id.cardBit4, R.id.cardBit5, R.id.cardBit6, R.id.cardBit7
        };
        int[] bitWeightIds = {
                R.id.tvBitWeight0, R.id.tvBitWeight1, R.id.tvBitWeight2, R.id.tvBitWeight3,
                R.id.tvBitWeight4, R.id.tvBitWeight5, R.id.tvBitWeight6, R.id.tvBitWeight7
        };
        int[] bitStateIds = {
                R.id.tvBitState0, R.id.tvBitState1, R.id.tvBitState2, R.id.tvBitState3,
                R.id.tvBitState4, R.id.tvBitState5, R.id.tvBitState6, R.id.tvBitState7
        };

        for (int i = 0; i < 8; i++) {
            final int bitIndex = i;
            bitCards[i] = findViewById(bitCardIds[i]);
            bitWeights[i] = findViewById(bitWeightIds[i]);
            bitStates[i] = findViewById(bitStateIds[i]);
            bitCards[i].setOnClickListener(v -> {
                octets[selectedOctet] ^= BIT_WEIGHTS[bitIndex];
                refreshAllUi();
            });
        }

        View btnReset = findViewById(R.id.btnResetMask);
        btnReset.setOnClickListener(v -> loadCidrPreset(26));
    }

    private void buildCheatsheetRows() {
        LinearLayout container = findViewById(R.id.cheatsheetContainer);
        float density = getResources().getDisplayMetrics().density;
        int padH = (int) (12 * density);
        int padV = (int) (10 * density);

        for (int cidr = CHEATSHEET_MIN_CIDR; cidr <= CHEATSHEET_MAX_CIDR; cidr++) {
            int rowIdx = cidr - CHEATSHEET_MIN_CIDR;
            final int rowCidr = cidr;

            View divider = new View(this);
            divider.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, (int) Math.max(1, density)));
            divider.setBackgroundColor(ContextCompat.getColor(this, R.color.stroke_grid_gray));
            container.addView(divider);

            LinearLayout row = new LinearLayout(this);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(padH, padV, padH, padV);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> loadCidrPreset(rowCidr));

            TextView tvCidr = makeTableCell("/" + cidr, 0.9f, Gravity.START);
            TextView tvMask = makeTableCell(SubnetEngine.getSubnetMask(cidr), 2.1f, Gravity.START);
            TextView tvBlock = makeTableCell(String.valueOf(SubnetEngine.getBlockSize(cidr)), 1.0f, Gravity.END);
            TextView tvHosts = makeTableCell(String.valueOf(SubnetEngine.getUsableHosts(cidr)), 1.0f, Gravity.END);

            row.addView(tvCidr);
            row.addView(tvMask);
            row.addView(tvBlock);
            row.addView(tvHosts);

            cheatsheetRows[rowIdx] = row;
            cheatsheetCells[rowIdx][0] = tvCidr;
            cheatsheetCells[rowIdx][1] = tvMask;
            cheatsheetCells[rowIdx][2] = tvBlock;
            cheatsheetCells[rowIdx][3] = tvHosts;

            container.addView(row);
        }
    }

    private TextView makeTableCell(String text, float weight, int gravity) {
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight);
        tv.setLayoutParams(lp);
        tv.setText(text);
        tv.setGravity(gravity);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary_white));
        return tv;
    }

    private void loadCidrPreset(int cidr) {
        long mask = SubnetEngine.cidrToMaskLong(cidr);
        octets[0] = (int) ((mask >> 24) & 0xFF);
        octets[1] = (int) ((mask >> 16) & 0xFF);
        octets[2] = (int) ((mask >> 8) & 0xFF);
        octets[3] = (int) (mask & 0xFF);
        selectedOctet = 3;
        refreshAllUi();
    }

    private void refreshAllUi() {
        int cyan = ContextCompat.getColor(this, R.color.accent_cyan);
        int cyanDim = ContextCompat.getColor(this, R.color.accent_cyan_dim);
        int cardBg = ContextCompat.getColor(this, R.color.surface_card);
        int strokeGray = ContextCompat.getColor(this, R.color.stroke_grid_gray);
        int white = ContextCompat.getColor(this, R.color.text_primary_white);
        int gray = ContextCompat.getColor(this, R.color.text_secondary_gray);
        int errorRed = ContextCompat.getColor(this, R.color.status_error_red);
        float density = getResources().getDisplayMetrics().density;
        int selectedStrokePx = (int) Math.max(2, 1.5f * density);
        int defaultStrokePx = (int) Math.max(1, density);

        // 1. Update 4 interactive octet cards
        for (int i = 0; i < 4; i++) {
            boolean isSelected = (i == selectedOctet);
            octetValues[i].setText(String.valueOf(octets[i]));
            octetBinaries[i].setText(toBinary8(octets[i]));

            octetCards[i].setCardBackgroundColor(isSelected ? cyanDim : cardBg);
            octetCards[i].setStrokeColor(isSelected ? cyan : strokeGray);
            octetCards[i].setStrokeWidth(isSelected ? selectedStrokePx : defaultStrokePx);

            octetLabels[i].setTextColor(isSelected ? cyan : gray);
            octetValues[i].setTextColor(isSelected ? cyan : white);
            octetBinaries[i].setTextColor(isSelected ? cyan : gray);
        }

        // 2. Update 8-bit binary toggle grid for the selected octet
        tvBitGridTitle.setText("OCTET " + (selectedOctet + 1) + " · 8-BIT BINARY TOGGLE GRID");
        int currentOctetVal = octets[selectedOctet];
        for (int i = 0; i < 8; i++) {
            boolean bitOn = (currentOctetVal & BIT_WEIGHTS[i]) != 0;
            bitStates[i].setText(bitOn ? "1" : "0");
            bitCards[i].setCardBackgroundColor(bitOn ? cyanDim : cardBg);
            bitCards[i].setStrokeColor(bitOn ? cyan : strokeGray);
            bitCards[i].setStrokeWidth(bitOn ? selectedStrokePx : defaultStrokePx);
            bitWeights[i].setTextColor(bitOn ? cyan : gray);
            bitStates[i].setTextColor(bitOn ? white : gray);
        }

        // 3. Calculate live 32-bit mask, CIDR, Block Size, and Usable Hosts
        long maskLong = (((long) octets[0] & 0xFFL) << 24)
                | (((long) octets[1] & 0xFFL) << 16)
                | (((long) octets[2] & 0xFFL) << 8)
                | ((long) octets[3] & 0xFFL);
        String dottedMask = SubnetEngine.longToIp(maskLong);
        int cidr = SubnetEngine.maskLongToCidr(maskLong);

        if (cidr >= 0) {
            cardLiveOutput.setStrokeColor(cyan);
            tvLiveMaskOutput.setText(dottedMask + " (/" + cidr + ")");
            tvLiveCidrBadge.setText("VALID");
            tvLiveCidrBadge.setTextColor(ContextCompat.getColor(this, R.color.status_correct_green));

            int hostBits = 32 - cidr;
            tvLiveMaskSubtext.setText(
                    cidr + " network-bits set (" + hostBits + " host bits) \u2192 Subnet Mask = " + dottedMask);
            tvLiveMaskSubtext.setTextColor(gray);

            int blockIncrement = SubnetEngine.getInterestingOctetBlockSize(cidr);
            long usableHosts = SubnetEngine.getUsableHosts(cidr);
            if (cidr >= 24) {
                tvBlockSizeValue.setText(String.valueOf(blockIncrement));
            } else {
                int interestingOctet = (cidr / 8) + 1;
                tvBlockSizeValue.setText(blockIncrement + " (Oct " + interestingOctet + ")");
            }
            tvBlockSizeValue.setTextColor(cyan);

            if (cidr == 31) {
                tvUsableHostsValue.setText("2 (P2P)");
            } else if (cidr == 32) {
                tvUsableHostsValue.setText("1 (Host)");
            } else {
                tvUsableHostsValue.setText(NumberFormat.getIntegerInstance(Locale.US).format(usableHosts));
            }
            tvUsableHostsValue.setTextColor(cyan);
        } else {
            cardLiveOutput.setStrokeColor(errorRed);
            tvLiveMaskOutput.setText(dottedMask);
            tvLiveCidrBadge.setText("INVALID");
            tvLiveCidrBadge.setTextColor(errorRed);
            tvLiveMaskSubtext.setText("Subnet masks must have contiguous 1-bits from the left.");
            tvLiveMaskSubtext.setTextColor(errorRed);
            tvBlockSizeValue.setText("—");
            tvBlockSizeValue.setTextColor(gray);
            tvUsableHostsValue.setText("—");
            tvUsableHostsValue.setTextColor(gray);
        }

        // 4. Auto-highlight matching row in CIDR Cheatsheet (/24 to /30)
        for (int rowCidr = CHEATSHEET_MIN_CIDR; rowCidr <= CHEATSHEET_MAX_CIDR; rowCidr++) {
            int rowIdx = rowCidr - CHEATSHEET_MIN_CIDR;
            boolean isMatch = (rowCidr == cidr);
            cheatsheetRows[rowIdx].setBackgroundColor(isMatch ? cyanDim : cardBg);

            for (int col = 0; col < 4; col++) {
                TextView cell = cheatsheetCells[rowIdx][col];
                if (isMatch) {
                    cell.setTextColor(col == 0 ? cyan : white);
                    cell.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                } else {
                    cell.setTextColor(col == 0 ? cyan : white);
                    cell.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
                }
            }
        }
    }

    private static String toBinary8(int value) {
        StringBuilder sb = new StringBuilder(8);
        for (int weight : BIT_WEIGHTS) {
            sb.append((value & weight) != 0 ? '1' : '0');
        }
        return sb.toString();
    }
}
