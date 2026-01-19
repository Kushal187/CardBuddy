package edu.northeastern.numad25sp_group7_project;

import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {
    private String userId;
    private SessionManager sessionManager;
    private HomeFragment homeFragment;
    private AccountFragment accountFragment;
    private RewardsFragment rewardsFragment;
    private CardsFragment cardsFragment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize SessionManager
        sessionManager = new SessionManager(this);

        // Get userId from either intent or session
        userId = getIntent().getStringExtra("userId");
        if (userId == null) {
            userId = sessionManager.getUserId();
        }

        // If still no userId, redirect to login
        if (userId == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        // Initialize UI components
        BottomNavigationView bottomNavigationView = findViewById(R.id.bottom_navigation);

        // Initialize fragments
        homeFragment = new HomeFragment();
        accountFragment = new AccountFragment();
        rewardsFragment = new RewardsFragment();
        cardsFragment = new CardsFragment();

        // Pass userId to all fragments
        Bundle bundle = new Bundle();
        bundle.putString("userId", userId);
        homeFragment.setArguments(bundle);
        accountFragment.setArguments(bundle);
        rewardsFragment.setArguments(bundle);
        cardsFragment.setArguments(bundle);

        // Set default fragment
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, homeFragment, "HOME")
                    .commit();
            bottomNavigationView.setSelectedItemId(R.id.nav_home);
        }

        // Bottom navigation listener
        bottomNavigationView.setOnItemSelectedListener(item -> {
            Fragment selectedFragment = null;
            String tag = null;

            switch (item.getItemId()) {
                case R.id.nav_home:
                    selectedFragment = homeFragment;
                    tag = "HOME";
                    break;
                case R.id.nav_account:
                    selectedFragment = accountFragment;
                    tag = "ACCOUNT";
                    break;
                case R.id.nav_rewards:
                    selectedFragment = rewardsFragment;
                    tag = "REWARDS";
                    break;
                case R.id.nav_cards:
                    selectedFragment = cardsFragment;
                    tag = "CARDS";
                    break;
            }

            if (selectedFragment != null) {
                FragmentManager fragmentManager = getSupportFragmentManager();
                Fragment existingFragment = fragmentManager.findFragmentByTag(tag);

                if (existingFragment != null) {
                    fragmentManager.beginTransaction()
                            .replace(R.id.fragment_container, existingFragment, tag)
                            .commit();
                } else {
                    fragmentManager.beginTransaction()
                            .replace(R.id.fragment_container, selectedFragment, tag)
                            .commit();
                }
            }
            return true;
        });
    }
}