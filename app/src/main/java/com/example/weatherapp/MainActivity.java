package com.example.weatherapp;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.DecimalFormat;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private EditText cityNameInput;
    private Button searchButton;
    private TextView weatherInfoText;
    private ProgressBar progressBar;
    private CardView weatherCard;

    // Modern way to handle background tasks, replacing deprecated AsyncTask
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final Handler mainThreadHandler = new Handler(Looper.getMainLooper());
    private static final DecimalFormat df = new DecimalFormat("0.0");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize views from the layout file
        cityNameInput = findViewById(R.id.cityName);
        searchButton = findViewById(R.id.search);
        // This is the corrected ID for the TextView that will show the weather
        weatherInfoText = findViewById(R.id.weatherInfo);
        progressBar = findViewById(R.id.progressBar);
        weatherCard = findViewById(R.id.weatherCard);

        searchButton.setOnClickListener(view -> {
            String city = cityNameInput.getText().toString().trim();
            hideKeyboard(view); // Hide keyboard after search button is pressed

            if (!city.isEmpty()) {
                // Construct the URL and fetch data
                String url = "https://api.openweathermap.org/data/2.5/weather?q=" + city +
                        "&appid=3b1ad298766a74f9e4dc397728c18fa8&units=metric";
                fetchWeatherData(url);
            } else {
                Toast.makeText(MainActivity.this, "Please enter a city name", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void fetchWeatherData(final String urlString) {
        // Show loading state and hide previous results
        showLoading(true);

        // Run the network request on a background thread
        executorService.execute(() -> {
            HttpURLConnection urlConnection = null;
            try {
                URL url = new URL(urlString);
                urlConnection = (HttpURLConnection) url.openConnection();
                urlConnection.connect();

                int responseCode = urlConnection.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK) { // Success
                    String result = readStream(urlConnection.getInputStream());
                    // Post the successful result to the main thread for UI update
                    mainThreadHandler.post(() -> parseAndDisplayWeather(result));
                } else { // Handle errors like "city not found" (404)
                    mainThreadHandler.post(() -> showError("City not found. Please check the name."));
                }
            } catch (IOException e) {
                e.printStackTrace();
                mainThreadHandler.post(() -> showError("Network error. Please try again."));
            } finally {
                if (urlConnection != null) {
                    urlConnection.disconnect();
                }
            }
        });
    }

    private String readStream(InputStream in) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in));
        StringBuilder result = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            result.append(line);
        }
        return result.toString();
    }

    private void parseAndDisplayWeather(String jsonString) {
        if (jsonString == null || jsonString.isEmpty()) {
            showError("No data received from server.");
            return;
        }

        try {
            JSONObject jsonObject = new JSONObject(jsonString);

            // Extracting city name
            String city = jsonObject.getString("name");

            // Extracting weather description
            String description = jsonObject.getJSONArray("weather").getJSONObject(0).getString("description");
            description = description.substring(0, 1).toUpperCase() + description.substring(1); // Capitalize first letter

            // Extracting main weather data
            JSONObject main = jsonObject.getJSONObject("main");
            String temp = df.format(main.getDouble("temp"));
            String feelsLike = df.format(main.getDouble("feels_like"));
            int humidity = main.getInt("humidity");

            // Format the final string to be displayed
            String displayText = "City: " + city + "\n" +
                    "Weather: " + description + "\n" +
                    "Temperature: " + temp + "°C\n" +
                    "Feels Like: " + feelsLike + "°C\n" +
                    "Humidity: " + humidity + "%";

            // Update UI with the new data
            weatherInfoText.setText(displayText);
            showLoading(false); // Hide loading and show the card

        } catch (JSONException e) {
            e.printStackTrace();
            showError("Error parsing weather data.");
        }
    }

    private void showLoading(boolean isLoading) {
        if (isLoading) {
            progressBar.setVisibility(View.VISIBLE);
            weatherCard.setVisibility(View.GONE);
        } else {
            progressBar.setVisibility(View.GONE);
            weatherCard.setVisibility(View.VISIBLE);
        }
    }

    private void showError(String message) {
        progressBar.setVisibility(View.GONE);
        weatherCard.setVisibility(View.GONE);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }
}
