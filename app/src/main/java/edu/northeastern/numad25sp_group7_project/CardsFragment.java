package edu.northeastern.numad25sp_group7_project;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class CardsFragment extends Fragment {
    private DatabaseReference mDatabase;
    private LinearLayout cardsContainer;
    private String userId;
    private List<CardData> cardDataList = new ArrayList<>();

    private static class CardData {
        String id;
        String name;
        double used;
        double limit;
        double utilization;
        double rewards;
        int dueDate;
        List<RewardCategory> categories;

        CardData(String id, String name, double used, double limit, double utilization,
                 double rewards, int dueDate, List<RewardCategory> categories) {
            this.id = id;
            this.name = name;
            this.used = used;
            this.limit = limit;
            this.utilization = utilization;
            this.rewards = rewards;
            this.dueDate = dueDate;
            this.categories = categories;
        }
    }

    private static class RewardCategory {
        String category;
        double percentage;

        RewardCategory(String category, double percentage) {
            this.category = category;
            this.percentage = percentage;
        }
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            userId = getArguments().getString("userId");
        }
        mDatabase = FirebaseDatabase.getInstance().getReference();
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_cards, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        cardsContainer = view.findViewById(R.id.cardsContainer);
        loadUserCards();
    }

    private void loadUserCards() {
        if (userId == null || userId.isEmpty()) return;

        mDatabase.child("users").child(userId).child("cards").addListenerForSingleValueEvent(
                new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot dataSnapshot) {
                        cardDataList.clear();
                        cardsContainer.removeAllViews();

                        for (DataSnapshot cardSnapshot : dataSnapshot.getChildren()) {
                            String cardName = cardSnapshot.getKey();
                            if (cardName == null) continue;

                            // Get values directly from user's card data (consistent with HomeFragment)
                            Object limitObj = cardSnapshot.child("limit").getValue();
                            Object usedObj = cardSnapshot.child("utilization").getValue();
                            Object rewardsObj = cardSnapshot.child("rewards").getValue();
                            Object paymentDateObj = cardSnapshot.child("paymentDate").getValue();

                            double limit = parseDoubleSafely(limitObj != null ? limitObj.toString() : "0");
                            double used = parseDoubleSafely(usedObj != null ? usedObj.toString() : "0");
                            double rewards = parseDoubleSafely(rewardsObj != null ? rewardsObj.toString() : "0");
                            int paymentDate = parseIntSafely(paymentDateObj != null ? paymentDateObj.toString() : "1");

                            double utilization = 0.0;
                            if (limit > 0) {
                                utilization = (used / limit) * 100;
                            }

                            loadCardDetails(cardName, used, limit, utilization, rewards, paymentDate);
                        }
                    }

                    @Override
                    public void onCancelled(DatabaseError databaseError) {
                        Log.e("Firebase", "Database error: " + databaseError.getMessage());
                        // Handle error
                    }
                });
    }

    private void loadCardDetails(String cardName, double used, double limit, double utilization,
                                 double rewards, int paymentDate) {
        mDatabase.child("cards").addListenerForSingleValueEvent(
                new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot dataSnapshot) {
                        for (DataSnapshot cardSnapshot : dataSnapshot.getChildren()) {
                            String globalCardName = cardSnapshot.child("name").getValue(String.class);
                            if (globalCardName != null && globalCardName.equals(cardName)) {
                                String cardId = cardSnapshot.getKey();
                                int dueDate = cardSnapshot.child("dueDate").getValue(Integer.class);
                                DataSnapshot categoriesSnapshot = cardSnapshot.child("categories");

                                List<RewardCategory> categories = new ArrayList<>();
                                for (DataSnapshot categorySnapshot : categoriesSnapshot.getChildren()) {
                                    String category = categorySnapshot.getKey();
                                    Object percentageObj = categorySnapshot.getValue();
                                    double percentage = 0.0;

                                    if (percentageObj instanceof Integer) {
                                        percentage = ((Integer) percentageObj).doubleValue();
                                    } else if (percentageObj instanceof Double) {
                                        percentage = (Double) percentageObj;
                                    } else if (percentageObj instanceof Long) {
                                        percentage = ((Long) percentageObj).doubleValue();
                                    }

                                    if (category != null) {
                                        categories.add(new RewardCategory(category, percentage));
                                    }
                                }

                                CardData cardData = new CardData(
                                        cardId, cardName, used, limit, utilization,
                                        rewards, dueDate, categories
                                );
                                cardDataList.add(cardData);
                                addCardToView(cardData);
                                break;
                            }
                        }
                    }

                    @Override
                    public void onCancelled(DatabaseError databaseError) {
                        Log.e("Firebase", "Database error: " + databaseError.getMessage());
                        // Handle error
                    }
                });
    }

    private void addCardToView(CardData cardData) {
        LayoutInflater inflater = LayoutInflater.from(getContext());
        View cardView = inflater.inflate(R.layout.card_item_detailed, cardsContainer, false);

        ImageView cardImage = cardView.findViewById(R.id.cardImage);
        int imageResId = getResources().getIdentifier(
                getImageName(cardData.id),
                "drawable",
                requireContext().getPackageName()
        );
        if (imageResId != 0) {
            cardImage.setImageResource(imageResId);
        }

        TextView cardNameText = cardView.findViewById(R.id.cardNameText);
        cardNameText.setText(cardData.name);

        TextView creditUsedText = cardView.findViewById(R.id.creditUsedText);
        creditUsedText.setText(String.format("Credit Used: $%.2f", cardData.used));

        TextView creditLimitText = cardView.findViewById(R.id.creditLimitText);
        creditLimitText.setText(String.format("Credit Limit: $%.2f", cardData.limit));

        TextView rewardsText = cardView.findViewById(R.id.rewardsText);
        rewardsText.setText(String.format("Rewards: $%.2f", cardData.rewards));

        TextView utilizationText = cardView.findViewById(R.id.utilizationText);
        utilizationText.setText(String.format("Utilization: %.1f%%", cardData.utilization));

//        // Set due date with current month
//        TextView dueDateText = cardView.findViewById(R.id.dueDateText);
//        Calendar calendar = Calendar.getInstance();
//        SimpleDateFormat monthFormat = new SimpleDateFormat("MMMM", Locale.getDefault());
//        String monthName = monthFormat.format(calendar.getTime());
//        dueDateText.setText(String.format("Due Date: %s %d", monthName, cardData.dueDate));

        TextView dueDateText = cardView.findViewById(R.id.dueDateText);
        Calendar calendar = Calendar.getInstance();
        int currentDay = calendar.get(Calendar.DAY_OF_MONTH);

        if (currentDay > cardData.dueDate) {
            // Move to next month
            calendar.add(Calendar.MONTH, 1);
        }

        SimpleDateFormat monthFormat = new SimpleDateFormat("MMMM", Locale.getDefault());
        String monthName = monthFormat.format(calendar.getTime());
        dueDateText.setText(String.format("Due Date: %s %d", monthName, cardData.dueDate));

        Button payButton = cardView.findViewById(R.id.payButton);
        payButton.setOnClickListener(v -> {
            String paymentUrl = getPaymentUrl(cardData.id);
            if (paymentUrl != null) {
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(paymentUrl));
                startActivity(browserIntent);
            } else {
                Toast.makeText(getContext(), "Payment website not available", Toast.LENGTH_SHORT).show();
            }
        });

        TextView rewardsCategoriesText = cardView.findViewById(R.id.rewardsCategoriesText);
        StringBuilder categoriesBuilder = new StringBuilder("Rewards: ");
        for (RewardCategory category : cardData.categories) {
            categoriesBuilder.append(String.format("%s (%.1f%%) \n",
                    formatCategoryName(category.category), category.percentage));
        }
        rewardsCategoriesText.setText(categoriesBuilder.toString().trim());
        cardsContainer.addView(cardView);
    }

    private String getImageName(String cardId) {
        switch (cardId) {
            case "amexBlueCashEveryday":
                return "amex_bc";
            case "amazonPrimeVisa":
                return "amazon_pv";
            case "chaseFreedomUnlimited":
                return "chase_ful";
            case "costcoCitiVisa":
                return "costco_citi";
            case "discoverItCashback":
                return "discover_it";
            default:
                return "";
        }
    }

    private String getPaymentUrl(String cardId) {
        switch (cardId) {
            case "amexBlueCashEveryday":
                return "https://www.americanexpress.com/en-us/account/login";
            case "amazonPrimeVisa":
                return "https://www.chase.com/personal/credit-cards/amazon";
            case "chaseFreedomUnlimited":
                return "https://www.chase.com/personal/credit-cards/freedom/freedom-unlimited";
            case "costcoCitiVisa":
                return "https://www.citi.com/credit-cards/credit-card-details/citi.action?ID=citi-costco-anywhere-visa-credit-card";
            case "discoverItCashback":
                return "https://portal.discover.com/customersvcs/universalLogin/ac_main";
            default:
                return null;
        }
    }

    private String formatCategoryName(String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }

        String[] words = str.split("(?=[A-Z])");

        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (result.length() > 0) {
                result.append(" ");
            }
            result.append(word.substring(0, 1).toUpperCase())
                    .append(word.substring(1).toLowerCase());
        }

        return result.toString();
    }

    private double parseDoubleSafely(String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private int parseIntSafely(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 1; // Default to 1st of month if parsing fails
        }
    }
}