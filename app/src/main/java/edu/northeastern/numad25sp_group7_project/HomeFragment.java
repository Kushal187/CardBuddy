package edu.northeastern.numad25sp_group7_project;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class HomeFragment extends Fragment {
    private DatabaseReference mDatabase;
    private LinearLayout cardsLayout;
    private String userId;
    private String userName;
    private boolean isDataLoaded = false;
    private List<CardData> cardDataList = new ArrayList<>();
    private TextView creditScoreText, creditUsedSummaryText, rewardsSummaryText, utilizationSummaryText;
    private ImageView refreshButton;
    private int currentCreditScore = 650; // Default score

    // New fields for available cards
    private RecyclerView availableCardsRecyclerView;
    private AvailableCardsAdapter availableCardsAdapter;
    private List<AvailableCard> availableCardsList = new ArrayList<>();

    private static class CardData {
        String name;
        double used;
        double limit;
        double utilization;
        double rewards;

        CardData(String name, double used, double limit, double utilization, double rewards) {
            this.name = name;
            this.used = used;
            this.limit = limit;
            this.utilization = utilization;
            this.rewards = rewards;
        }
    }

    private static class AvailableCard {
        String id;
        String name;

        AvailableCard(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private class AvailableCardsAdapter extends RecyclerView.Adapter<AvailableCardsAdapter.AvailableCardViewHolder> {
        private List<AvailableCard> cards;

        AvailableCardsAdapter(List<AvailableCard> cards) {
            this.cards = cards;
        }

        @NonNull
        @Override
        public AvailableCardViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_available_card, parent, false);
            return new AvailableCardViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull AvailableCardViewHolder holder, int position) {
            AvailableCard card = cards.get(position);
            holder.cardName.setText(card.name);

            // Set card image from drawable
            int imageResId = getResources().getIdentifier(
                    getImageName(card.id),
                    "drawable",
                    requireContext().getPackageName()
            );
            if (imageResId != 0) {
                holder.cardImage.setImageResource(imageResId);
            }

            holder.addButton.setOnClickListener(v -> {
                String applicationUrl = getApplicationUrl(card.id);
                if (applicationUrl != null) {
                    Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(applicationUrl));
                    startActivity(browserIntent);
                } else {
                    Toast.makeText(getContext(), "Application website not available", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @Override
        public int getItemCount() {
            return cards.size();
        }

        class AvailableCardViewHolder extends RecyclerView.ViewHolder {
            ImageView cardImage;
            TextView cardName;
            TextView addButton;

            AvailableCardViewHolder(@NonNull View itemView) {
                super(itemView);
                cardImage = itemView.findViewById(R.id.cardImage);
                cardName = itemView.findViewById(R.id.cardName);
                addButton = itemView.findViewById(R.id.addButton);
            }
        }
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRetainInstance(true);

        Bundle args = getArguments();
        if (args != null) {
            userId = args.getString("userId");
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        // Initialize credit summary views
        creditScoreText = view.findViewById(R.id.creditScoreText);
        creditUsedSummaryText = view.findViewById(R.id.creditUsedSummaryText);
        rewardsSummaryText = view.findViewById(R.id.rewardsSummaryText);
        utilizationSummaryText = view.findViewById(R.id.utilizationSummaryText);
        refreshButton = view.findViewById(R.id.refreshButton);

        refreshButton.setOnClickListener(v -> refreshCreditScore());

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        cardsLayout = view.findViewById(R.id.cardsLayout);

        // Initialize available cards RecyclerView
        availableCardsRecyclerView = view.findViewById(R.id.availableCardsRecyclerView);
        availableCardsRecyclerView.setLayoutManager(new LinearLayoutManager(
                getContext(),
                LinearLayoutManager.HORIZONTAL,
                false
        ));
        availableCardsAdapter = new AvailableCardsAdapter(availableCardsList);
        availableCardsRecyclerView.setAdapter(availableCardsAdapter);

        if (userName != null) {
            updateGreeting(userName);
        }

        if (!isDataLoaded) {
            loadUserData();
            loadAvailableCards();
        } else {
            redrawCards();
            updateCreditSummary();
            updateCreditScoreDisplay();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        saveCreditScore();
    }

    private void loadUserData() {
        if (userId == null || userId.isEmpty()) return;

        mDatabase = FirebaseDatabase.getInstance().getReference();
        cardDataList.clear();
        if (cardsLayout != null) {
            cardsLayout.removeAllViews();
        }

        // Load user's name
        mDatabase.child("users").child(userId).child("name").addListenerForSingleValueEvent(
                new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot dataSnapshot) {
                        if (dataSnapshot.exists()) {
                            userName = dataSnapshot.getValue(String.class);
                            updateGreeting(userName);
                        }
                    }

                    @Override
                    public void onCancelled(DatabaseError databaseError) {
                        Log.e("Firebase", "Database error: " + databaseError.getMessage());
                        // Handle error
                    }
                }
        );

        // Load user's credit score
        mDatabase.child("users").child(userId).child("creditScore").addListenerForSingleValueEvent(
                new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot dataSnapshot) {
                        if (dataSnapshot.exists()) {
                            Long score = dataSnapshot.getValue(Long.class);
                            if (score != null) {
                                currentCreditScore = score.intValue();
                                updateCreditScoreDisplay();
                            }
                        }
                    }

                    @Override
                    public void onCancelled(DatabaseError databaseError) {
                        Log.e("Firebase", "Database error: " + databaseError.getMessage());
                        // Handle error
                    }
                }
        );

        // Load user's cards
        mDatabase.child("users").child(userId).child("cards").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                if (!dataSnapshot.exists()) return;

                for (DataSnapshot cardSnapshot : dataSnapshot.getChildren()) {
                    String cardName = cardSnapshot.getKey();
                    if (cardName == null) continue;

                    Object limitObj = cardSnapshot.child("limit").getValue();
                    Object usedObj = cardSnapshot.child("utilization").getValue();
                    Object rewardsObj = cardSnapshot.child("rewards").getValue();

                    double limit = parseDoubleSafely(limitObj != null ? limitObj.toString() : "0");
                    double used = parseDoubleSafely(usedObj != null ? usedObj.toString() : "0");
                    double rewards = parseDoubleSafely(rewardsObj != null ? rewardsObj.toString() : "0");

                    double utilizationPercentage = 0.0;
                    if (limit > 0) {
                        utilizationPercentage = (used / limit) * 100;
                    }

                    cardDataList.add(new CardData(
                            cardName,
                            used,
                            limit,
                            utilizationPercentage,
                            rewards
                    ));
                }

                isDataLoaded = true;
                redrawCards();
                updateCreditSummary();

                if (currentCreditScore == 650) {
                    currentCreditScore = calculateCreditScore();
                    updateCreditScoreDisplay();
                    saveCreditScore();
                }
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                Log.e("Firebase", "Database error: " + databaseError.getMessage());
                // Handle error
            }
        });
    }

    private void loadAvailableCards() {
        if (userId == null || userId.isEmpty()) return;

        mDatabase.child("cards").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                if (!dataSnapshot.exists()) return;

                // First get all card names the user already has
                Set<String> userCardNames = new HashSet<>();
                for (CardData card : cardDataList) {
                    userCardNames.add(card.name);
                }

                // Now find cards the user doesn't have
                availableCardsList.clear();
                for (DataSnapshot cardSnapshot : dataSnapshot.getChildren()) {
                    String cardId = cardSnapshot.getKey();
                    String cardName = cardSnapshot.child("name").getValue(String.class);

                    if (cardId != null && cardName != null && !userCardNames.contains(cardName)) {
                        availableCardsList.add(new AvailableCard(cardId, cardName));
                    }
                }

                // Update the adapter
                if (availableCardsAdapter != null) {
                    availableCardsAdapter.notifyDataSetChanged();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                Log.e("Firebase", "Database error: " + databaseError.getMessage());
                // Handle error
            }
        });
    }

    private String getImageName(String cardId) {
        switch (cardId) {
            case "amexBlueCashEveryday": return "amex_bc";
            case "amazonPrimeVisa": return "amazon_pv";
            case "chaseFreedomUnlimited": return "chase_ful";
            case "costcoCitiVisa": return "costco_citi";
            case "discoverItCashback": return "discover_it";
            default: return "";
        }
    }
    private String getApplicationUrl(String cardId) {
        switch (cardId) {
            case "amexBlueCashEveryday":
                return "https://www.americanexpress.com/us/credit-cards/card/blue-cash-everyday/";
            case "amazonPrimeVisa":
                return "https://www.amazon.com/Amazon-Prime-Visa-Signature-Card/dp/BT00LN946S";
            case "chaseFreedomUnlimited":
                return "https://creditcards.chase.com/cash-back-credit-cards/freedom/unlimited";
            case "costcoCitiVisa":
                return "https://www.citi.com/credit-cards/credit-card-details/citi.action?ID=citi-costco-anywhere-visa-credit-card";
            case "discoverItCashback":
                return "https://www.discover.com/credit-cards/cash-back/it-card.html";
            default:
                return null;
        }
    }

    private void updateCreditSummary() {
        double totalUsed = 0;
        double totalLimit = 0;
        double totalRewards = 0;

        for (CardData card : cardDataList) {
            totalUsed += card.used;
            totalLimit += card.limit;
            totalRewards += card.rewards;
        }

        double totalUtilization = 0;
        if (totalLimit > 0) {
            totalUtilization = (totalUsed / totalLimit) * 100;
        }

        creditUsedSummaryText.setText(String.format("Credit Used: $%.2f", totalUsed));
        rewardsSummaryText.setText(String.format("Rewards: $%.2f", totalRewards));
        utilizationSummaryText.setText(String.format("Utilization: %.1f%%", totalUtilization));
    }

    private void refreshCreditScore() {
        currentCreditScore = calculateCreditScore();
        updateCreditScoreDisplay();
        saveCreditScore();
    }

    private void saveCreditScore() {
        if (userId != null && !userId.isEmpty()) {
            mDatabase.child("users").child(userId).child("creditScore").setValue(currentCreditScore);
        }
    }

    private void updateCreditScoreDisplay() {
        creditScoreText.setText("Credit Score: " + currentCreditScore);
    }

    private int calculateCreditScore() {
        if (cardDataList.isEmpty()) {
            return 650;
        }

        double totalUsed = 0;
        double totalLimit = 0;

        for (CardData card : cardDataList) {
            totalUsed += card.used;
            totalLimit += card.limit;
        }

        double utilization = (totalLimit > 0) ? (totalUsed / totalLimit) * 100 : 0;
        int numberOfCards = cardDataList.size();

        int baseScore = 650;
        double utilizationFactor = 0;
        if (utilization < 10) {
            utilizationFactor = 50;
        } else if (utilization < 30) {
            utilizationFactor = 30;
        } else if (utilization < 50) {
            utilizationFactor = 0;
        } else {
            utilizationFactor = -50;
        }

        double cardCountFactor = Math.min(numberOfCards * 10, 50);
        double limitFactor = Math.min(totalLimit / 10000, 50);

        int score = (int) (baseScore + utilizationFactor + cardCountFactor + limitFactor);
        Random random = new Random();
        score += random.nextInt(41) - 20;

        return Math.min(Math.max(score, 300), 850);
    }

    private void updateGreeting(String name) {
        if (getView() != null) {
            TextView greetText = getView().findViewById(R.id.greetText);
            greetText.setText("Welcome Back, " + name);
        }
    }

    private void redrawCards() {
        if (cardsLayout != null) {
            cardsLayout.removeAllViews();
            for (CardData cardData : cardDataList) {
                addCardToLayout(cardData);
            }
        }
    }

    private void addCardToLayout(CardData cardData) {
        if (getContext() == null) return;

        LayoutInflater inflater = LayoutInflater.from(getContext());
        View cardView = inflater.inflate(R.layout.card_view_item, cardsLayout, false);

        TextView nameText = cardView.findViewById(R.id.cardNameText);
        nameText.setText(cardData.name);

        TextView creditUsedText = cardView.findViewById(R.id.creditUsedText);
        creditUsedText.setText(String.format("Credit Used: $%.2f", cardData.used));

        TextView creditLimitText = cardView.findViewById(R.id.creditLimitText);
        creditLimitText.setText(String.format("Credit Limit: $%.2f", cardData.limit));

        TextView rewardsText = cardView.findViewById(R.id.rewardsText);
        rewardsText.setText(String.format("Rewards: $%.2f", cardData.rewards));

        TextView utilizationText = cardView.findViewById(R.id.utilizationText);
        utilizationText.setText(String.format("Utilization: %.1f%%", cardData.utilization));

        cardsLayout.addView(cardView);
    }

    private double parseDoubleSafely(String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }
}