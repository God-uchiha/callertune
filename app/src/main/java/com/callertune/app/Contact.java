package com.callertune.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Contact {
    public long id;
    public String lookupKey;
    public String name;
    public String photoUri;
    public String ringtone;
    public final List<String> numbers = new ArrayList<>();

    // Search text worked out once per contact, so typing in the search box does no string building.
    private String searchName;
    private String searchDigits;
    private int searchedNumbers = -1;

    public String numberSummary() {
        if (numbers.isEmpty()) return "No phone number";
        return numbers.size() == 1 ? numbers.get(0) : numbers.get(0) + "  (+" + (numbers.size() - 1) + " more)";
    }

    /** Ready the search text. Safe to call from a background thread after the contact is filled in. */
    public void prepareSearch() {
        searchName = (name == null ? "" : name).toLowerCase(Locale.getDefault());
        StringBuilder all = new StringBuilder();
        for (String n : numbers) all.append(Numbers.digits(n)).append(' ');
        searchDigits = all.toString();
        searchedNumbers = numbers.size();
    }

    /**
     * True when the name contains the text, or, for a query with digits, any number does.
     * query must already be lower case; digits is the query's digits ("" when it has none).
     */
    public boolean matches(String query, String digits) {
        if (searchedNumbers != numbers.size() || searchName == null) prepareSearch();
        if (query.isEmpty() || searchName.contains(query)) return true;
        return !digits.isEmpty() && searchDigits.contains(digits);
    }
}