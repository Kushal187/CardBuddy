package edu.northeastern.numad25sp_group7_project;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

public class CardSelectionActivity extends AppCompatActivity {

    private EditText amexLimitInput, chaseLimitInput, amazonLimitInput, discoverLimitInput, costcoLimitInput;
    private EditText ssnInput;
    private CheckBox amexBlueCashCheckBox, chaseFreedomCheckBox, amazonPrimeVisaCheckBox, discoverITCheckBox, costcoCitiCheckBox;
    private Button saveButton;
    private String userId;
    private DatabaseReference databaseReference;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_card_selection);

        // Initialize Firebase Realtime Database reference
        databaseReference = FirebaseDatabase.getInstance().getReference("users");

        // Get the userId passed from SignupActivity
        userId = getIntent().getStringExtra("userId");

        // Initialize UI components
        amexLimitInput = findViewById(R.id.amexLimitInput);
        chaseLimitInput = findViewById(R.id.chaseLimitInput);
        amazonLimitInput = findViewById(R.id.amazonLimitInput);
        discoverLimitInput = findViewById(R.id.discoverLimitInput);
        costcoLimitInput = findViewById(R.id.costcoLimitInput);
        ssnInput = findViewById(R.id.ssnEditText);  // Initialize SSN input field

        amexBlueCashCheckBox = findViewById(R.id.amexBlueCashCheckBox);
        chaseFreedomCheckBox = findViewById(R.id.chaseFreedomCheckBox);
        amazonPrimeVisaCheckBox = findViewById(R.id.amazonPrimeCheckBox);
        discoverITCheckBox = findViewById(R.id.discoverCheckBox);
        costcoCitiCheckBox = findViewById(R.id.costcoCheckBox);

        saveButton = findViewById(R.id.continueButton);

        // Save button click listener
        saveButton.setOnClickListener(view -> saveCardSelection());
    }

    private void saveCardSelection() {
        // Get card selection and limits from the UI
        boolean isAmexSelected = amexBlueCashCheckBox.isChecked();
        String amexLimit = amexLimitInput.getText().toString().trim();

        boolean isChaseSelected = chaseFreedomCheckBox.isChecked();
        String chaseLimit = chaseLimitInput.getText().toString().trim();

        boolean isAmazonSelected = amazonPrimeVisaCheckBox.isChecked();
        String amazonLimit = amazonLimitInput.getText().toString().trim();

        boolean isDiscoverSelected = discoverITCheckBox.isChecked();
        String discoverLimit = discoverLimitInput.getText().toString().trim();

        boolean isCostcoSelected = costcoCitiCheckBox.isChecked();
        String costcoLimit = costcoLimitInput.getText().toString().trim();

        // Get the SSN input from the user
        String ssn = ssnInput.getText().toString().trim();

        // Input validation for SSN length
        if (!isValidSSN(ssn)) {
            Toast.makeText(this, "Please enter a valid SSN (9 digits long)", Toast.LENGTH_SHORT).show();
            return;
        }

        // Input validation for limits
        if (isAmexSelected && TextUtils.isEmpty(amexLimit)) {
            Toast.makeText(this, "Please enter a limit for Amex card", Toast.LENGTH_SHORT).show();
            return;
        }

        if (isChaseSelected && TextUtils.isEmpty(chaseLimit)) {
            Toast.makeText(this, "Please enter a limit for Chase card", Toast.LENGTH_SHORT).show();
            return;
        }

        if (isAmazonSelected && TextUtils.isEmpty(amazonLimit)) {
            Toast.makeText(this, "Please enter a limit for Amazon Prime Visa card", Toast.LENGTH_SHORT).show();
            return;
        }

        if (isDiscoverSelected && TextUtils.isEmpty(discoverLimit)) {
            Toast.makeText(this, "Please enter a limit for Discover card", Toast.LENGTH_SHORT).show();
            return;
        }

        if (isCostcoSelected && TextUtils.isEmpty(costcoLimit)) {
            Toast.makeText(this, "Please enter a limit for Costco Citi card", Toast.LENGTH_SHORT).show();
            return;
        }

        Query ssnQuery = databaseReference.orderByChild("ssn").equalTo(ssn);
        ssnQuery.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                boolean duplicateFound = false;
                for (DataSnapshot ds : snapshot.getChildren()) {
                    if (!ds.getKey().equals(userId)) {
                        duplicateFound = true;
                        break;
                    }
                }
                if (duplicateFound) {
                    Toast.makeText(CardSelectionActivity.this, "SSN already registered", Toast.LENGTH_SHORT).show();
                } else {
                    storeSSN(userId, ssn);

                    if (isAmexSelected) {
                        saveCardDetails("Amex Blue Cash Everyday", amexLimit, "1", amexLimit, userId, ssn);
                    }
                    if (isChaseSelected) {
                        saveCardDetails("Chase Freedom Unlimited", chaseLimit, "5", chaseLimit, userId, ssn);
                    }
                    if (isAmazonSelected) {
                        saveCardDetails("Amazon Prime Visa", amazonLimit, "8", amazonLimit, userId, ssn);
                    }
                    if (isDiscoverSelected) {
                        saveCardDetails("Discover IT Cashback", discoverLimit, "10", discoverLimit, userId, ssn);
                    }
                    if (isCostcoSelected) {
                        saveCardDetails("Costco Citi Anywhere Visa", costcoLimit, "2", costcoLimit, userId, ssn);
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e("Firebase", "Database error: " + error.getMessage());
                Toast.makeText(CardSelectionActivity.this, "Database error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private boolean isValidSSN(String ssn) {
        return ssn.length() == 9 && TextUtils.isDigitsOnly(ssn);
    }

    private void storeSSN(String userId, String ssn) {
        databaseReference.child(userId).child("ssn").setValue(ssn)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(CardSelectionActivity.this, "SSN saved!", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(CardSelectionActivity.this, "Error saving SSN", Toast.LENGTH_SHORT).show();
                });
    }

    private void saveCardDetails(String cardName, String cardLimit, String paymentDate, String cardUtilization, String userId, String ssn) {
        // Calculate utilization as 5% of the limit
        double limit = Double.parseDouble(cardLimit);
        double utilization = limit * 0.05;
        utilization = Math.round(utilization * 100.0) / 100.0;

        // Calculate rewards as 3% of utilization
        double rewards = utilization * 0.03;
        rewards = Math.round(rewards * 100.0) / 100.0;

        // Create Card object with details
        Card card = new Card(cardLimit, paymentDate, utilization, rewards);

        // Save the card details under the user's card name and SSN in the database
        databaseReference.child(userId).child("cards").child(cardName).setValue(card)
                .addOnSuccessListener(aVoid -> {
                    SessionManager sessionManager = new SessionManager(this);
                    sessionManager.createLoginSession(userId);
//                    Toast.makeText(CardSelectionActivity.this, cardName + " card saved!", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(CardSelectionActivity.this, MainActivity.class);
                    intent.putExtra("userId", userId);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(CardSelectionActivity.this, "Error saving " + cardName + " card", Toast.LENGTH_SHORT).show();
                });
    }
}
