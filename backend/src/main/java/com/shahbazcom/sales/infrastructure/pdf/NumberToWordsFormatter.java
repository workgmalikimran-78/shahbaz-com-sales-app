package com.shahbazcom.sales.infrastructure.pdf;

import java.math.BigDecimal;

/**
 * South Asian (lakh/crore) grouping for the "Amount in Words" line on a payment receipt, matching
 * how collection slips are written by hand in this market, e.g. 155050 -> "One Lac Fifty Five
 * Thousand Fifty" rather than the Western thousand/million grouping. Ported from
 * mobile-app/src/utils/numberToWords.ts, which renders the same line in the mobile UI.
 */
public final class NumberToWordsFormatter {

    private static final String[] ONES = {
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen",
    };
    private static final String[] TENS = {
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety",
    };

    private NumberToWordsFormatter() {}

    public static String amountToWords(BigDecimal amount) {
        long whole = amount.abs().longValue();
        if (whole == 0) {
            return "Zero";
        }

        long crore = whole / 10000000;
        long lakh = (whole % 10000000) / 100000;
        long thousand = (whole % 100000) / 1000;
        long rest = whole % 1000;

        StringBuilder result = new StringBuilder();
        if (crore > 0) {
            appendSegment(result, threeDigitsToWords(crore) + " Crore");
        }
        if (lakh > 0) {
            appendSegment(result, threeDigitsToWords(lakh) + " Lac");
        }
        if (thousand > 0) {
            appendSegment(result, threeDigitsToWords(thousand) + " Thousand");
        }
        if (rest > 0) {
            appendSegment(result, threeDigitsToWords(rest));
        }
        return result.toString();
    }

    /** "Rupees One Lac Fifty Five Thousand Fifty Only" - the full phrase as written at the bottom of a collection slip. */
    public static String amountToWordsPhrase(BigDecimal amount) {
        return "Rupees " + amountToWords(amount) + " Only";
    }

    private static void appendSegment(StringBuilder result, String segment) {
        if (!result.isEmpty()) {
            result.append(' ');
        }
        result.append(segment);
    }

    private static String threeDigitsToWords(long n) {
        StringBuilder parts = new StringBuilder();
        if (n >= 100) {
            parts.append(ONES[(int) (n / 100)]).append(" Hundred");
            n %= 100;
        }
        if (n >= 20) {
            if (!parts.isEmpty()) {
                parts.append(' ');
            }
            parts.append(TENS[(int) (n / 10)]);
            if (n % 10 != 0) {
                parts.append(' ').append(ONES[(int) (n % 10)]);
            }
        } else if (n > 0) {
            if (!parts.isEmpty()) {
                parts.append(' ');
            }
            parts.append(ONES[(int) n]);
        }
        return parts.toString();
    }
}
