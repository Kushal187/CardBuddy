package edu.northeastern.numad25sp_group7_project;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.libraries.places.api.Places;
import com.google.android.libraries.places.api.model.Place;
import com.google.android.libraries.places.api.model.PlaceLikelihood;
import com.google.android.libraries.places.api.net.FindCurrentPlaceRequest;
import com.google.android.libraries.places.api.net.FetchPlaceRequest;
import com.google.android.libraries.places.api.net.PlacesClient;
import com.google.android.material.chip.Chip;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;

public class RewardsFragment extends Fragment {

    private static final String TAG = "RewardsFragment";
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1001;
    private static final int NOTIFICATION_PERMISSION_REQUEST_CODE = 1002;

    // UI Components
    private RecyclerView nearbyPlacesRecyclerView;
    private NearbyPlacesAdapter nearbyPlacesAdapter;
    private Chip chipRestaurants, chipGasStations, chipGrocery, chipTravel;
    private SwipeRefreshLayout swipeRefreshLayout;
    private TextInputEditText searchEditText;

    // Data
    private final List<PlaceWithReward> nearbyPlaces = new ArrayList<>();
    private final List<PlaceWithReward> allPlaces = new ArrayList<>();
    private List<CardData> userCards = new ArrayList<>();
    private String currentFilter = null;
    private String userId;

    // Location Services
    private FusedLocationProviderClient fusedLocationClient;
    private PlacesClient placesClient;
    private LocationCallback locationCallback;
    private boolean isTrackingLocation = false;
    private long lastLocationUpdateTime = 0;
    private static final long LOCATION_UPDATE_INTERVAL = 30000; // 30 seconds

    // Notification Tracking
    private String currentPlaceId;
    private long placeArrivalTime;
    private static final long MIN_STAY_DURATION = 30 * 1000;
    private static final int NOTIFICATION_ID = 100;
    private static final String CHANNEL_ID = "rewards_notification_channel";

    private static final String NOTIFICATION_CHANNEL_ID = "rewards_notification_channel";
    private static final String NOTIFICATION_CHANNEL_NAME = "Reward Notifications";
    private static final String NOTIFICATION_CHANNEL_DESC = "Notifications for credit card rewards";

    // Firebase
    private DatabaseReference databaseReference;

    private ProgressBar progressBar;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            userId = args.getString("userId");
        }

        // Initialize services
        initializePlacesAPI();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireContext());
        databaseReference = FirebaseDatabase.getInstance().getReference();
        createNotificationChannel();
    }

    private void initializePlacesAPI() {
        if (!Places.isInitialized()) {
            Places.initialize(requireContext(), "AIzaSyD8vxT3Dd40HWv4ciwwsUUWqBiOI_3NscY");
        }
        placesClient = Places.createClient(requireContext());
    }


    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    NOTIFICATION_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription(NOTIFICATION_CHANNEL_DESC);
            channel.enableLights(true);
            channel.setLightColor(Color.BLUE);
            channel.enableVibration(true);
            channel.setVibrationPattern(new long[]{0, 250, 250, 250});
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            channel.setBypassDnd(true);  // Bypass Do Not Disturb

            NotificationManager manager = requireContext().getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_rewards, container, false);
        initViews(view);
        setupChipListeners();
        loadUserCards();
        return view;
    }

    private void initViews(View view) {
        nearbyPlacesRecyclerView = view.findViewById(R.id.nearbyPlacesRecyclerView);
        nearbyPlacesRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        nearbyPlacesAdapter = new NearbyPlacesAdapter(nearbyPlaces);
        nearbyPlacesRecyclerView.setAdapter(nearbyPlacesAdapter);

        chipRestaurants = view.findViewById(R.id.chipRestaurants);
        chipGasStations = view.findViewById(R.id.chipGasStations);
        chipGrocery = view.findViewById(R.id.chipGrocery);
        chipTravel = view.findViewById(R.id.chipTravel);

        swipeRefreshLayout = view.findViewById(R.id.swipeRefreshLayout);
        swipeRefreshLayout.setOnRefreshListener(this::refreshPlaces);

        swipeRefreshLayout.setColorSchemeResources(
                android.R.color.holo_blue_bright,
                android.R.color.holo_green_light,
                android.R.color.holo_orange_light,
                android.R.color.holo_red_light
        );

        searchEditText = view.findViewById(R.id.searchEditText);

        progressBar = view.findViewById(R.id.progressBar);
        setupSearchListener();
    }

    private void showLoading() {
        progressBar.setVisibility(View.VISIBLE);
        nearbyPlacesRecyclerView.setVisibility(View.GONE);
    }

    private void hideLoading() {
        progressBar.setVisibility(View.GONE);
        nearbyPlacesRecyclerView.setVisibility(View.VISIBLE);
    }

    private void setupChipListeners() {
        chipRestaurants.setOnCheckedChangeListener((buttonView, isChecked) -> {
            currentFilter = isChecked ? "RESTAURANT" : null;
            filterPlaces();
        });

        chipGasStations.setOnCheckedChangeListener((buttonView, isChecked) -> {
            currentFilter = isChecked ? "GAS_STATION" : null;
            filterPlaces();
        });

        chipGrocery.setOnCheckedChangeListener((buttonView, isChecked) -> {
            currentFilter = isChecked ? "GROCERY_OR_SUPERMARKET" : null;
            filterPlaces();
        });

        chipTravel.setOnCheckedChangeListener((buttonView, isChecked) -> {
            currentFilter = isChecked ? "TRAVEL" : null;
            filterPlaces();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isTrackingLocation) {
            lastLocationUpdateTime = System.currentTimeMillis() - LOCATION_UPDATE_INTERVAL;
            checkLocationPermission();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        stopLocationUpdates();
    }


    private void checkLocationPermission() {
        if (ActivityCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            checkNotificationPermission();
            getCurrentLocation();
        } else {
            requestLocationPermission();
        }
    }


    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(),
                    Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {

                // Only ask if we should show rationale
                if (shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Notification Permission Needed")
                            .setMessage("This app needs notification permission to show card recommendations when you're near stores.")
                            .setPositiveButton("OK", (dialog, which) -> {
                                requestPermissions(
                                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                                        NOTIFICATION_PERMISSION_REQUEST_CODE
                                );
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                } else {
                    requestPermissions(
                            new String[]{Manifest.permission.POST_NOTIFICATIONS},
                            NOTIFICATION_PERMISSION_REQUEST_CODE
                    );
                }
            }
        }
    }

    private void showPermissionExplanationDialog() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Notification Permission Needed")
                .setMessage("This app needs notification permission to show card recommendations when you're near stores.")
                .setPositiveButton("OK", (d, w) -> {
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                            NOTIFICATION_PERMISSION_REQUEST_CODE);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void requestLocationPermission() {
        requestPermissions(
                new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                LOCATION_PERMISSION_REQUEST_CODE
        );
    }

    private void getCurrentLocation() {
        if (ActivityCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        LocationRequest locationRequest = LocationRequest.create()
                .setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY)
                .setInterval(LOCATION_UPDATE_INTERVAL)
                .setFastestInterval(LOCATION_UPDATE_INTERVAL)
                .setMaxWaitTime(LOCATION_UPDATE_INTERVAL);

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {
                if (locationResult == null || !isAdded() || getContext() == null) {
                    return; // Skip if fragment isn't attached
                }

                try {
                    for (Location location : locationResult.getLocations()) {
                        if (location != null) {
                            checkCurrentPlace(location);
                            findCurrentPlaces();
                            break;
                        }
                    }
                } catch (IllegalStateException e) {
                    Log.e(TAG, "Fragment not attached", e);
                }
            }
        };

        fusedLocationClient.requestLocationUpdates(locationRequest,
                locationCallback,
                Looper.getMainLooper());
        isTrackingLocation = true;
    }


    private void checkCurrentPlace(Location location) {
        try {
            if (!isAdded() || getContext() == null) return;
            if (ActivityCompat.checkSelfPermission(requireContext(),
                    Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                return;
            }

            List<Place.Field> placeFields = Arrays.asList(
                    Place.Field.NAME,
                    Place.Field.ADDRESS,
                    Place.Field.TYPES,
                    Place.Field.ID
            );

            FindCurrentPlaceRequest request = FindCurrentPlaceRequest.newInstance(placeFields);
            placesClient.findCurrentPlace(request)
                    .addOnSuccessListener(response -> {
                        if (!response.getPlaceLikelihoods().isEmpty()) {
                            PlaceLikelihood mostLikelyPlace = response.getPlaceLikelihoods().get(0);
                            Place place = mostLikelyPlace.getPlace();

                            // Only proceed if this place has valid types
                            if (place.getTypes() != null && !place.getTypes().isEmpty()) {
                                String category = getMainCategory(place.getTypes());
                                if (!category.equals("Other")) {
                                    CardMatch bestCard = findBestCardForPlace(place.getTypes());

                                    // Only track places that have a valid card match
                                    if (!bestCard.cardName.equals("No Card")) {
                                        if (!place.getId().equals(currentPlaceId)) {
                                            currentPlaceId = place.getId();
                                            placeArrivalTime = System.currentTimeMillis();
                                        } else {
                                            long currentTime = System.currentTimeMillis();
                                            if (currentTime - placeArrivalTime > MIN_STAY_DURATION) {
                                                showNotificationForPlace(place);
                                                placeArrivalTime = currentTime; // Reset timer
                                            }
                                        }
                                    } else {
                                        // No valid card for this place, reset tracking
                                        currentPlaceId = null;
                                    }
                                } else {
                                    // Place category is "Other", reset tracking
                                    currentPlaceId = null;
                                }
                            }
                        }
                    });
        } catch (IllegalStateException e) {
            Log.e(TAG, "Fragment not attached", e);
        }
    }

    private void showNotificationForPlace(Place place) {
        if (!isAdded() || getContext() == null) return;
        CardMatch bestCard = findBestCardForPlace(place.getTypes());

        // Double-check we have a valid card match before showing notification
        if (bestCard.cardName.equals("No Card")) {
            return;
        }

        // Create intent for when notification is tapped
        Intent intent = new Intent(requireContext(), MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                requireContext(),
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        // Build the notification
        Notification notification = new NotificationCompat.Builder(requireContext(), NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_cards)
                .setLargeIcon(BitmapFactory.decodeResource(getResources(), getCardImageRes(bestCard.cardId)))
                .setContentTitle("Use your " + bestCard.cardName + " here!")
                .setContentText("Get " + bestCard.rewardText + " at " + place.getName())
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setVibrate(new long[]{0, 250, 250, 250})
                .setDefaults(NotificationCompat.DEFAULT_SOUND)
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText("For maximum rewards, use your " + bestCard.cardName
                                + " card at " + place.getName() + " to get " + bestCard.rewardText))
                .build();

        // Show the notification
        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(requireContext());
        if (ActivityCompat.checkSelfPermission(requireContext(),
                Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            notificationManager.notify(place.getId().hashCode(), notification);
        }
    }

    private void stopLocationUpdates() {
        if (locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
            isTrackingLocation = false;
        }
    }

    private void refreshPlaces() {
        allPlaces.clear();
        nearbyPlaces.clear();
        nearbyPlacesAdapter.notifyDataSetChanged();
        lastLocationUpdateTime = 0;
        getCurrentLocation();
    }

    private void setupSearchListener() {
        searchEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                filterPlacesBySearch(s.toString().toLowerCase().trim());
            }
        });
    }

    private void filterPlacesBySearch(String query) {
        if (query.isEmpty()) {
            filterPlaces();
            return;
        }

        List<PlaceWithReward> filtered = new ArrayList<>();
        for (PlaceWithReward place : allPlaces) {
            if ((place.name != null && place.name.toLowerCase().contains(query)) ||
                    (place.address != null && place.address.toLowerCase().contains(query))) {
                if (currentFilter == null || matchesCurrentFilter(place.category)) {
                    filtered.add(place);
                }
            }
        }

        nearbyPlaces.clear();
        nearbyPlaces.addAll(filtered);
        nearbyPlacesAdapter.notifyDataSetChanged();

        if (filtered.isEmpty()) {
            Toast.makeText(getContext(), "No places found matching '" + query + "'", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadUserCards() {
        if (userId == null) {
            Toast.makeText(getContext(), "User not identified", Toast.LENGTH_SHORT).show();
            return;
        }
        showLoading();
        databaseReference.child("cards").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot cardsSnapshot) {
                databaseReference.child("users").child(userId).child("cards")
                        .addListenerForSingleValueEvent(new ValueEventListener() {
                            @Override
                            public void onDataChange(@NonNull DataSnapshot userCardsSnapshot) {
                                userCards = new ArrayList<>();
                                Map<String, String> cardNameToIdMap = new HashMap<>();

                                for (DataSnapshot cardSnapshot : cardsSnapshot.getChildren()) {
                                    String cardId = cardSnapshot.getKey();
                                    String cardName = cardSnapshot.child("name").getValue(String.class);
                                    if (cardName != null) {
                                        cardNameToIdMap.put(cardName, cardId);
                                    }
                                }

                                for (DataSnapshot userCardSnapshot : userCardsSnapshot.getChildren()) {
                                    String userCardName = userCardSnapshot.getKey();
                                    String cardId = cardNameToIdMap.get(userCardName);

                                    if (cardId != null) {
                                        DataSnapshot cardSnapshot = cardsSnapshot.child(cardId);
                                        if (cardSnapshot.exists()) {
                                            Map<String, Double> categories = new HashMap<>();
                                            DataSnapshot categoriesSnapshot = cardSnapshot.child("categories");

                                            for (DataSnapshot categorySnapshot : categoriesSnapshot.getChildren()) {
                                                categories.put(
                                                        categorySnapshot.getKey(),
                                                        categorySnapshot.getValue(Double.class)
                                                );
                                            }

                                            userCards.add(new CardData(cardId, userCardName, categories));
                                        }
                                    }
                                }

                                checkLocationPermission();
                            }

                            @Override
                            public void onCancelled(@NonNull DatabaseError error) {
                                Log.e(TAG, "Failed to load user cards: " + error.getMessage());
                                Toast.makeText(getContext(), "Failed to load cards", Toast.LENGTH_SHORT).show();
                            }
                        });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Failed to load card templates: " + error.getMessage());
                Toast.makeText(getContext(), "Failed to load card templates", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void findCurrentPlaces() {
        if (!isAdded() || getContext() == null) return;
        long currentTime = System.currentTimeMillis();
        if (currentTime - lastLocationUpdateTime < LOCATION_UPDATE_INTERVAL) {
            return;
        }
        lastLocationUpdateTime = currentTime;
        showLoading();

        if (ActivityCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        List<Place.Field> placeFields = Arrays.asList(
                Place.Field.NAME,
                Place.Field.ADDRESS,
                Place.Field.TYPES,
                Place.Field.ID
        );

        FindCurrentPlaceRequest request = FindCurrentPlaceRequest.newInstance(placeFields);
        placesClient.findCurrentPlace(request)
                .addOnSuccessListener(response -> {
                    allPlaces.clear();
                    nearbyPlaces.clear();

                    for (PlaceLikelihood placeLikelihood : response.getPlaceLikelihoods()) {
                        Place place = placeLikelihood.getPlace();
                        if (place.getId() != null) {
                            fetchPlaceDetails(place.getId());
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Place search error: " + e.getMessage());
                    Toast.makeText(getContext(), "Failed to search places", Toast.LENGTH_SHORT).show();
                });
    }

    private void fetchPlaceDetails(String placeId) {
        List<Place.Field> placeFields = Arrays.asList(
                Place.Field.NAME,
                Place.Field.ADDRESS,
                Place.Field.TYPES
        );

        FetchPlaceRequest request = FetchPlaceRequest.newInstance(placeId, placeFields);
        placesClient.fetchPlace(request)
                .addOnSuccessListener(response -> {
                    Place place = response.getPlace();
                    if (place.getName() == null || place.getAddress() == null || place.getTypes() == null) {
                        checkRefreshComplete();
                        return;
                    }

                    String category = getMainCategory(place.getTypes());
                    if (category.equals("Other")) {
                        checkRefreshComplete();
                        return;
                    }

                    CardMatch bestCard = findBestCardForPlace(place.getTypes());
                    PlaceWithReward placeWithReward = new PlaceWithReward(
                            place.getName(),
                            place.getAddress(),
                            category,
                            bestCard.cardName,
                            bestCard.rewardText,
                            getCardImageRes(bestCard.cardId)
                    );

                    allPlaces.add(placeWithReward);
                    if (matchesCurrentFilter(category)) {
                        nearbyPlaces.add(placeWithReward);
                        nearbyPlacesAdapter.notifyDataSetChanged();
                    }
                    checkRefreshComplete();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Place details error: " + e.getMessage());
                    checkRefreshComplete();
                });
    }

    private void checkRefreshComplete() {
        hideLoading();
        if (swipeRefreshLayout.isRefreshing()) {
            swipeRefreshLayout.setRefreshing(false);
        }
    }

    private boolean matchesCurrentFilter(String category) {
        if (currentFilter == null) return true;

        switch (currentFilter) {
            case "RESTAURANT":
                return category.equalsIgnoreCase("Restaurant");
            case "GAS_STATION":
                return category.equalsIgnoreCase("Gas Station");
            case "GROCERY_OR_SUPERMARKET":
                return category.equalsIgnoreCase("Grocery");
            case "TRAVEL":
                return category.equalsIgnoreCase("Travel");
            default:
                return false;
        }
    }

    private void filterPlaces() {
        String searchQuery = searchEditText.getText().toString().toLowerCase().trim();

        if (searchQuery.isEmpty()) {
            nearbyPlaces.clear();
            if (currentFilter == null) {
                nearbyPlaces.addAll(allPlaces);
            } else {
                for (PlaceWithReward place : allPlaces) {
                    if (matchesCurrentFilter(place.category)) {
                        nearbyPlaces.add(place);
                    }
                }
            }
        } else {
            filterPlacesBySearch(searchQuery);
            return;
        }

        nearbyPlacesAdapter.notifyDataSetChanged();

        if (nearbyPlaces.isEmpty()) {
            String message = currentFilter == null ?
                    "No places found nearby" :
                    "No " + currentFilter.toLowerCase() + " places found";
            Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
        }
    }

    private CardMatch findBestCardForPlace(List<Place.Type> placeTypes) {
        String category = placeTypeToCashbackCategory(placeTypes);

        if (!userCards.isEmpty()) {
            CardData bestCard = null;
            double highestCashback = 0;
            boolean usingOtherCategory = false;

            if (category != null) {
                for (CardData card : userCards) {
                    double cashback = card.getCashbackForCategory(category);
                    if (cashback > highestCashback) {
                        highestCashback = cashback;
                        bestCard = card;
                    }
                }
            }

            if (category == null || highestCashback == 0) {
                highestCashback = 0;
                usingOtherCategory = true;
                for (CardData card : userCards) {
                    double cashback = card.getCashbackForCategory("other");
                    if (cashback > highestCashback) {
                        highestCashback = cashback;
                        bestCard = card;
                    }
                }
            }

            if (bestCard != null && highestCashback > 0) {
                return new CardMatch(bestCard.id, bestCard.name, highestCashback + "% cashback");
            }
        }

        return new CardMatch("default", "No Card", "0% cashback");
    }

    private String placeTypeToCashbackCategory(List<Place.Type> placeTypes) {
        if (placeTypes == null) return null;

        for (Place.Type type : placeTypes) {
            switch (type) {
                case RESTAURANT:
                case FOOD:
                case CAFE:
                case BAR:
                case BAKERY:
                case MEAL_TAKEAWAY:
                case MEAL_DELIVERY:
                    return "restaurants";
                case GAS_STATION:
                    return "gas";
                case GROCERY_OR_SUPERMARKET:
                case SUPERMARKET:
                case CONVENIENCE_STORE:
                case LIQUOR_STORE:
                    return "grocery";
                case DEPARTMENT_STORE:
                    return "departmentStores";
                case TRAVEL_AGENCY:
                case AIRPORT:
                case TRAIN_STATION:
                    return "travel";
                case PHARMACY:
                    return "drugstores";
            }
        }
        return null;
    }

    private String getMainCategory(List<Place.Type> placeTypes) {
        if (placeTypes == null) return "Other";

        for (Place.Type type : placeTypes) {
            switch (type) {
                case RESTAURANT:
                case FOOD:
                case CAFE:
                case BAR:
                case BAKERY:
                case MEAL_TAKEAWAY:
                case MEAL_DELIVERY:
                    return "Restaurant";
                case GAS_STATION:
                    return "Gas Station";
                case GROCERY_OR_SUPERMARKET:
                case SUPERMARKET:
                case CONVENIENCE_STORE:
                case LIQUOR_STORE:
                    return "Grocery";
                case DEPARTMENT_STORE:
                    return "Department Store";
                case TRAVEL_AGENCY:
                case AIRPORT:
                case TRAIN_STATION:
                    return "Travel";
                case PHARMACY:
                    return "Pharmacy";
            }
        }
        return "Other";
    }

    private int getCardImageRes(String cardId) {
        if (cardId == null) return R.drawable.ic_cards;

        switch (cardId) {
            case "amexBlueCashEveryday":
                return R.drawable.amex_bc;
            case "amazonPrimeVisa":
                return R.drawable.amazon_pv;
            case "chaseFreedomUnlimited":
                return R.drawable.chase_ful;
            case "costcoCitiVisa":
                return R.drawable.costco_citi;
            case "discoverItCashback":
                return R.drawable.discover_it;
            default:
                return R.drawable.ic_cards;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                getCurrentLocation();
            } else {
                Toast.makeText(getContext(), "Location permission required", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == NOTIFICATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(getContext(), "Notifications disabled", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // Data classes
    public static class CardData {
        final String id;
        final String name;
        final Map<String, Double> cashbackCategories;

        CardData(String id, String name, Map<String, Double> cashbackCategories) {
            this.id = id;
            this.name = name;
            this.cashbackCategories = new HashMap<>();
            for (Map.Entry<String, Double> entry : cashbackCategories.entrySet()) {
                this.cashbackCategories.put(entry.getKey(), entry.getValue().doubleValue());
            }
        }

        public double getCashbackForCategory(String category) {
            return cashbackCategories.getOrDefault(category.toLowerCase(), 0.0);
        }
    }

    private static class PlaceWithReward {
        final String name;
        final String address;
        final String category;
        final String bestCard;
        final String cashback;
        final int cardImageRes;

        PlaceWithReward(String name, String address, String category,
                        String bestCard, String cashback, int cardImageRes) {
            this.name = name;
            this.address = address;
            this.category = category;
            this.bestCard = bestCard;
            this.cashback = cashback;
            this.cardImageRes = cardImageRes;
        }
    }

    private static class CardMatch {
        final String cardId;
        final String cardName;
        final String rewardText;

        CardMatch(String cardId, String cardName, String rewardText) {
            this.cardId = cardId;
            this.cardName = cardName;
            this.rewardText = rewardText;
        }
    }

    private class NearbyPlacesAdapter extends RecyclerView.Adapter<NearbyPlacesAdapter.PlaceViewHolder> {
        private final List<PlaceWithReward> places;

        NearbyPlacesAdapter(List<PlaceWithReward> places) {
            this.places = places;
        }

        @NonNull
        @Override
        public PlaceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_nearby_place, parent, false);
            return new PlaceViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull PlaceViewHolder holder, int position) {
            PlaceWithReward place = places.get(position);
            holder.placeNameText.setText(place.name);
            holder.placeAddressText.setText(place.address);
            holder.bestCardText.setText(getString(R.string.best_card_format, place.bestCard));
            holder.cashbackText.setText(getString(R.string.rewards_format, place.cashback));
            holder.cardIconImage.setImageResource(place.cardImageRes);
        }

        @Override
        public int getItemCount() {
            return places.size();
        }

        class PlaceViewHolder extends RecyclerView.ViewHolder {
            final TextView placeNameText;
            final TextView placeAddressText;
            final TextView bestCardText;
            final TextView cashbackText;
            final ImageView cardIconImage;

            PlaceViewHolder(@NonNull View itemView) {
                super(itemView);
                placeNameText = itemView.findViewById(R.id.placeNameText);
                placeAddressText = itemView.findViewById(R.id.placeAddressText);
                bestCardText = itemView.findViewById(R.id.bestCardText);
                cashbackText = itemView.findViewById(R.id.cashbackText);
                cardIconImage = itemView.findViewById(R.id.cardIconImage);
            }
        }
    }
}