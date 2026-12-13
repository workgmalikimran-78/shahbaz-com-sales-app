const ONES = [
  "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
  "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen",
];
const TENS = ["", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"];

function threeDigitsToWords(n: number): string {
  const parts: string[] = [];
  if (n >= 100) {
    parts.push(`${ONES[Math.floor(n / 100)]} Hundred`);
    n %= 100;
  }
  if (n >= 20) {
    parts.push(TENS[Math.floor(n / 10)] + (n % 10 ? ` ${ONES[n % 10]}` : ""));
  } else if (n > 0) {
    parts.push(ONES[n]);
  }
  return parts.join(" ");
}

/**
 * South Asian (lakh/crore) grouping to match how collection slips are written by hand in this
 * market, e.g. 155050 -> "One Lac Fifty Five Thousand Fifty" (see the sample slip in the payment
 * collection feature request) rather than the Western thousand/million grouping.
 */
export function amountToWords(amount: number): string {
  const whole = Math.floor(Math.abs(amount));
  if (whole === 0) {
    return "Zero";
  }

  const crore = Math.floor(whole / 10000000);
  const lakh = Math.floor((whole % 10000000) / 100000);
  const thousand = Math.floor((whole % 100000) / 1000);
  const rest = whole % 1000;

  const segments: string[] = [];
  if (crore > 0) segments.push(`${threeDigitsToWords(crore)} Crore`);
  if (lakh > 0) segments.push(`${threeDigitsToWords(lakh)} Lac`);
  if (thousand > 0) segments.push(`${threeDigitsToWords(thousand)} Thousand`);
  if (rest > 0) segments.push(threeDigitsToWords(rest));

  return segments.join(" ");
}

/** "Rupees One Lac Fifty Five Thousand Fifty Only" - the full phrase as written at the bottom of a collection slip. */
export function amountToWordsPhrase(amount: number): string {
  return `Rupees ${amountToWords(amount)} Only`;
}
