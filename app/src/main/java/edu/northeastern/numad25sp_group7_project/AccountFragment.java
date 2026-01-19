package edu.northeastern.numad25sp_group7_project;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class AccountFragment extends Fragment {

    private TextView userName, emailId, ssnNumber;
    private Button updateEmailBtn, resetPasswordBtn, deleteAccountBtn, logoutBtn;
    private String userId;
    private DatabaseReference userRef;
    private SessionManager sessionManager;

    public AccountFragment() {
        // Required empty public constructor
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(requireContext());

        // Get userId from session
        userId = sessionManager.getUserId();
        if (userId == null) {
            redirectToLogin();
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_account, container, false);

        // Initialize views
        userName = view.findViewById(R.id.user_name);
        emailId = view.findViewById(R.id.email_id);
        ssnNumber = view.findViewById(R.id.ssn_number);
        updateEmailBtn = view.findViewById(R.id.btn_update_email);
        resetPasswordBtn = view.findViewById(R.id.btn_reset_password);
        deleteAccountBtn = view.findViewById(R.id.btn_delete_account);
        logoutBtn = view.findViewById(R.id.btn_logout);

        // Initialize Firebase
        userRef = FirebaseDatabase.getInstance().getReference("users").child(userId);

        // Load user data
        loadUserData();

        // Set up button listeners
        updateEmailBtn.setOnClickListener(v -> showUpdateEmailDialog());
        resetPasswordBtn.setOnClickListener(v -> showResetPasswordDialog());
        deleteAccountBtn.setOnClickListener(v -> showDeleteAccountDialog());
        logoutBtn.setOnClickListener(v -> logoutUser());

        return view;
    }

    private void loadUserData() {
        userRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    String name = snapshot.child("name").getValue(String.class);
                    String email = snapshot.child("email").getValue(String.class);
                    String ssn = snapshot.child("ssn").getValue(String.class);

                    userName.setText(name != null ? name : "User");
                    emailId.setText(email != null ? email : "No email");


                    if (ssn != null && ssn.length() == 9) {
                        String maskedSSN = "XXX-XX-" + ssn.substring(5);
                        ssnNumber.setText("SSN: " + maskedSSN);

                        // Store the formatted full SSN for hover display
                        String formattedSSN = ssn.substring(0, 3) + "-" + ssn.substring(3, 5) + "-" + ssn.substring(5);

                        ssnNumber.setOnTouchListener((v, event) -> {
                            switch (event.getAction()) {
                                case MotionEvent.ACTION_DOWN:

                                    ssnNumber.setText("SSN: " + formattedSSN);
                                    break;
                                case MotionEvent.ACTION_UP:
                                case MotionEvent.ACTION_CANCEL:

                                    ssnNumber.setText("SSN: " + maskedSSN);
                                    break;
                            }
                            return true;
                        });
                    } else {
                        ssnNumber.setText("SSN: " + (ssn != null ? ssn : "Not available"));
                        ssnNumber.setOnTouchListener(null); // Remove listener if no valid SSN
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e("Firebase", "Database error: " + error.getMessage());
                Toast.makeText(getContext(), "Failed to load user data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showUpdateEmailDialog() {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(getContext(), R.style.CustomDialogTheme);
        builder.setTitle("Update Email");

        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_update_email, null);
        builder.setView(dialogView);

        EditText newEmailInput = dialogView.findViewById(R.id.new_email_input);
        EditText passwordInput = dialogView.findViewById(R.id.password_input);

        builder.setPositiveButton("Update", (dialog, which) -> {
            String newEmail = newEmailInput.getText().toString().trim();
            String password = passwordInput.getText().toString().trim();

            if (validateEmailAndPassword(newEmail, password)) {
                updateEmail(newEmail, password);
            }
        });

        builder.setNegativeButton("Cancel", null);

        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private void showResetPasswordDialog() {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(getContext(), R.style.CustomDialogTheme);
        builder.setTitle("Reset Password");

        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_reset_password, null);
        builder.setView(dialogView);

        EditText currentPasswordInput = dialogView.findViewById(R.id.current_password_input);
        EditText newPasswordInput = dialogView.findViewById(R.id.new_password_input);
        EditText confirmPasswordInput = dialogView.findViewById(R.id.confirm_password_input);

        builder.setPositiveButton("Reset", (dialog, which) -> {
            String currentPassword = currentPasswordInput.getText().toString().trim();
            String newPassword = newPasswordInput.getText().toString().trim();
            String confirmPassword = confirmPasswordInput.getText().toString().trim();

            if (validatePasswords(currentPassword, newPassword, confirmPassword)) {
                resetPassword(currentPassword, newPassword);
            }
        });

        builder.setNegativeButton("Cancel", null);

        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.show();
    }

    private boolean validateEmailAndPassword(String email, String password) {
        if (email.isEmpty()) {
            Toast.makeText(getContext(), "Email cannot be empty", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(getContext(), "Please enter a valid email", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (password.isEmpty()) {
            Toast.makeText(getContext(), "Password cannot be empty", Toast.LENGTH_SHORT).show();
            return false;
        }

        return true;
    }

    private boolean validatePasswords(String currentPassword, String newPassword, String confirmPassword) {
        if (currentPassword.isEmpty()) {
            Toast.makeText(getContext(), "Current password cannot be empty", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (newPassword.isEmpty()) {
            Toast.makeText(getContext(), "New password cannot be empty", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (newPassword.length() < 6) {
            Toast.makeText(getContext(), "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (!newPassword.equals(confirmPassword)) {
            Toast.makeText(getContext(), "Passwords do not match", Toast.LENGTH_SHORT).show();
            return false;
        }

        return true;
    }

    private void updateEmail(String newEmail, String password) {
        userRef.child("password").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String currentPassword = snapshot.getValue(String.class);
                if (currentPassword != null && currentPassword.equals(password)) {
                    userRef.child("email").setValue(newEmail).addOnSuccessListener(aVoid -> {
                        Toast.makeText(getContext(), "Email updated successfully", Toast.LENGTH_SHORT).show();
                        emailId.setText(newEmail);
                    }).addOnFailureListener(e -> {
                        Toast.makeText(getContext(), "Failed to update email: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                } else {
                    Toast.makeText(getContext(), "Incorrect password", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e("Firebase", "Database error: " + error.getMessage());
                Toast.makeText(getContext(), "Failed to verify password", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void resetPassword(String currentPassword, String newPassword) {
        userRef.child("password").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String storedPassword = snapshot.getValue(String.class);
                if (storedPassword != null && storedPassword.equals(currentPassword)) {
                    userRef.child("password").setValue(newPassword).addOnSuccessListener(aVoid -> {
                        Toast.makeText(getContext(), "Password updated successfully", Toast.LENGTH_SHORT).show();
                    }).addOnFailureListener(e -> {
                        Toast.makeText(getContext(), "Failed to update password: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                } else {
                    Toast.makeText(getContext(), "Incorrect current password", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e("Firebase", "Database error: " + error.getMessage());
                Toast.makeText(getContext(), "Failed to verify password", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showDeleteAccountDialog() {
        new MaterialAlertDialogBuilder(getContext(), R.style.CustomDialogTheme).setTitle("Delete Account").setMessage("Are you sure you want to delete your account? This action cannot be undone.").setPositiveButton("Delete", (dialog, which) -> deleteAccount()).setNegativeButton("Cancel", null).show();
    }

    private void deleteAccount() {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(getContext(), R.style.CustomDialogTheme);
        builder.setTitle("Confirm Deletion");

        View dialogView = LayoutInflater.from(getContext()).inflate(R.layout.dialog_confirm_password, null);
        builder.setView(dialogView);

        EditText passwordInput = dialogView.findViewById(R.id.password_input);

        builder.setPositiveButton("Delete", (dialog, which) -> {
            String password = passwordInput.getText().toString().trim();
            if (!password.isEmpty()) {
                verifyAndDeleteAccount(password);
            } else {
                Toast.makeText(getContext(), "Please enter your password", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Cancel", null);

        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.show();
    }

    private void verifyAndDeleteAccount(String password) {
        userRef.child("password").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String storedPassword = snapshot.getValue(String.class);
                if (storedPassword != null && storedPassword.equals(password)) {
                    userRef.removeValue().addOnSuccessListener(aVoid -> {
                        Toast.makeText(getContext(), "Account deleted successfully", Toast.LENGTH_SHORT).show();
                        logoutUser();
                    }).addOnFailureListener(e -> {
                        Toast.makeText(getContext(), "Failed to delete account: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                } else {
                    Toast.makeText(getContext(), "Incorrect password", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e("Firebase", "Database error: " + error.getMessage());
                Toast.makeText(getContext(), "Failed to verify password", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void logoutUser() {
        sessionManager.logoutUser();
        redirectToLogin();
    }

    private void redirectToLogin() {
        Intent intent = new Intent(getActivity(), LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        requireActivity().finish();
    }
}