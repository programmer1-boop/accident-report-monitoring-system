package com.example.accidentreportandmonitoringsystem;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import com.example.accidentreportandmonitoringsystem.fragments.DispatcherHistoryFragment;
import com.example.accidentreportandmonitoringsystem.fragments.DispatcherIncidentsFragment;
import com.example.accidentreportandmonitoringsystem.fragments.DispatcherNewHomeFragment;
import com.example.accidentreportandmonitoringsystem.fragments.DispatcherProfileFragment;
import com.example.accidentreportandmonitoringsystem.fragments.DispatcherTeamsFragment;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;

public class DispatcherDashboardActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private final Fragment homeFragment = new DispatcherNewHomeFragment();
    private final Fragment incidentsFragment = new DispatcherIncidentsFragment();
    private final Fragment teamsFragment = new DispatcherTeamsFragment();
    private final Fragment historyFragment = new DispatcherHistoryFragment();
    private final Fragment profileFragment = new DispatcherProfileFragment();
    private final FragmentManager fm = getSupportFragmentManager();
    private Fragment activeFragment;

    private LinearLayout navDispHome, navDispIncidents, navDispTeams, navDispHistory, navDispProfile;
    private FrameLayout bgDispHome, bgDispIncidents, bgDispTeams, bgDispHistory, bgDispProfile;
    private ImageView ivDispHome, ivDispIncidents, ivDispTeams, ivDispHistory, ivDispProfile;
    private TextView tvDispHome, tvDispIncidents, tvDispTeams, tvDispHistory, tvDispProfile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.parseColor("#F8FAFC")));
        setContentView(R.layout.activity_dispatcher_dashboard);

        sessionManager = new SessionManager(this);

        navDispHome = findViewById(R.id.navDispHome);
        navDispIncidents = findViewById(R.id.navDispIncidents);
        navDispTeams = findViewById(R.id.navDispTeams);
        navDispHistory = findViewById(R.id.navDispHistory);
        navDispProfile = findViewById(R.id.navDispProfile);

        bgDispHome = findViewById(R.id.bgDispHome);
        bgDispIncidents = findViewById(R.id.bgDispIncidents);
        bgDispTeams = findViewById(R.id.bgDispTeams);
        bgDispHistory = findViewById(R.id.bgDispHistory);
        bgDispProfile = findViewById(R.id.bgDispProfile);

        ivDispHome = findViewById(R.id.ivDispHome);
        ivDispIncidents = findViewById(R.id.ivDispIncidents);
        ivDispTeams = findViewById(R.id.ivDispTeams);
        ivDispHistory = findViewById(R.id.ivDispHistory);
        ivDispProfile = findViewById(R.id.ivDispProfile);

        tvDispHome = findViewById(R.id.tvDispHome);
        tvDispIncidents = findViewById(R.id.tvDispIncidents);
        tvDispTeams = findViewById(R.id.tvDispTeams);
        tvDispHistory = findViewById(R.id.tvDispHistory);
        tvDispProfile = findViewById(R.id.tvDispProfile);

        if (savedInstanceState == null) {
            try {
                fm.beginTransaction().add(R.id.dispatcherFragmentContainer, profileFragment, "profile").hide(profileFragment).commit();
                fm.beginTransaction().add(R.id.dispatcherFragmentContainer, historyFragment, "history").hide(historyFragment).commit();
                fm.beginTransaction().add(R.id.dispatcherFragmentContainer, teamsFragment, "teams").hide(teamsFragment).commit();
                fm.beginTransaction().add(R.id.dispatcherFragmentContainer, incidentsFragment, "incidents").hide(incidentsFragment).commit();
                fm.beginTransaction().add(R.id.dispatcherFragmentContainer, homeFragment, "home").commit();
                activeFragment = homeFragment;
                updateNavSelection(0);
            } catch (Exception e) {
                Toast.makeText(this, "Error loading dispatcher dashboard: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }

        if (navDispHome != null) navDispHome.setOnClickListener(v -> selectTab(0, homeFragment));
        if (navDispIncidents != null) navDispIncidents.setOnClickListener(v -> selectTab(1, incidentsFragment));
        if (navDispTeams != null) navDispTeams.setOnClickListener(v -> selectTab(2, teamsFragment));
        if (navDispHistory != null) navDispHistory.setOnClickListener(v -> selectTab(3, historyFragment));
        if (navDispProfile != null) navDispProfile.setOnClickListener(v -> selectTab(4, profileFragment));
    }

    public void switchToTab(int index) {
        Fragment[] frags = {homeFragment, incidentsFragment, teamsFragment, historyFragment, profileFragment};
        if (index >= 0 && index < frags.length) {
            selectTab(index, frags[index]);
        }
    }

    private void selectTab(int index, Fragment target) {
        if (activeFragment != target && target != null) {
            try {
                fm.beginTransaction().hide(activeFragment).show(target).commit();
                activeFragment = target;
                updateNavSelection(index);
            } catch (Exception e) {
                Toast.makeText(this, "Navigation error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void updateNavSelection(int index) {
        FrameLayout[] bgs = {bgDispHome, bgDispIncidents, bgDispTeams, bgDispHistory, bgDispProfile};
        ImageView[] ivs = {ivDispHome, ivDispIncidents, ivDispTeams, ivDispHistory, ivDispProfile};
        TextView[] tvs = {tvDispHome, tvDispIncidents, tvDispTeams, tvDispHistory, tvDispProfile};

        int navy = Color.parseColor("#142B4A");
        int white = Color.parseColor("#FFFFFF");
        int trans = Color.TRANSPARENT;

        for (int i = 0; i < 5; i++) {
            if (bgs[i] != null) bgs[i].setBackgroundResource(i == index ? R.drawable.bg_nav_active_circle : trans);
            if (ivs[i] != null) ivs[i].setColorFilter(i == index ? navy : white);
            if (tvs[i] != null) {
                tvs[i].setTextColor(white);
                tvs[i].setTypeface(null, i == index ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            }
        }
    }
}
