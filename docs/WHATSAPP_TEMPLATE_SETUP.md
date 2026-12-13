# WhatsApp Invoice/Payment Notification: Message Template Setup

## Why this is needed

WhatsApp's Cloud API enforces a **24-hour customer service window**: a business can only send a
free-form text or document message to a customer who has messaged that business number within the
last 24 hours. Invoice and payment-receipt notifications in this app are always
**business-initiated** (the customer never messages first), so a free-form send fails almost every
time with error `131047` ("Re-engagement message").

The only reliable way to message a customer outside that window is a **pre-approved message
template**. The backend (`WhatsAppBusinessApiSender`) always sends both invoice and payment
notifications as a template message - see [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) Phase 7.
Until the relevant template below is created and **approved** by Meta, every WhatsApp send of that
document type (automatic, on posting, and the manual "Resend via WhatsApp" button) will fail - that
is expected, not a bug. The two templates are independent: approving one does not approve the
other.

## Invoice template to create

In [Meta Business Manager](https://business.facebook.com/) → **WhatsApp Manager** → your account →
**Message Templates** → **Create Template** (or via the same embedded dashboard flow you used for
the test number: **WhatsApp → API Setup**, there's a templates section alongside it):

| Field | Value |
|---|---|
| Name | `invoice_notification` (must match exactly - or set `WHATSAPP_INVOICE_TEMPLATE_NAME` to whatever you choose) |
| Category | **Utility** (transactional/account notification, not Marketing - Marketing templates have stricter sending limits and a different review bar) |
| Language | English (US) - `en_US` (or set `WHATSAPP_INVOICE_TEMPLATE_LANGUAGE` to match whatever you pick) |
| Header | Type: **Document** (dynamic - you'll be asked to upload a sample PDF just for the review, the real invoice PDF is supplied at send time) |
| Body | `Dear {{1}}, please find attached invoice {{2}} for {{3}}. Thank you for your business.` |
| Footer | none |
| Buttons | none |

When submitting, Meta requires **sample values** for each variable so reviewers can see real
output - use something like:

- `{{1}}` → `John Doe`
- `{{2}}` → `INV-000123`
- `{{3}}` → `1500.00`

Submit for review. Utility-category templates with plain text + a document header are usually
approved within minutes to a few hours (Meta's own guidance; occasionally up to 24h).

## Payment template to create

Same place, same process, separate template:

| Field | Value |
|---|---|
| Name | `payment_notification` (must match exactly - or set `WHATSAPP_PAYMENT_TEMPLATE_NAME` to whatever you choose) |
| Category | **Utility** |
| Language | English (US) - `en_US` (shares `WHATSAPP_INVOICE_TEMPLATE_LANGUAGE`/`invoice-template-language` with the invoice template - there is only one configured language today) |
| Header | Type: **Document** (dynamic - upload a sample receipt PDF for review; the real payment receipt PDF is supplied at send time) |
| Body | `Dear {{1}}, please find attached payment receipt {{2}} for {{3}}. Thank you for your business.` |
| Footer | none |
| Buttons | none |

Sample values for review:

- `{{1}}` → `John Doe`
- `{{2}}` → `PMT-000123`
- `{{3}}` → `1500.00`

## After approval

No code or redeploy is needed - the backend already reads both template names from config
(`app.notifications.whatsapp.invoice-template-name` / `payment-template-name` / `-language`, env
vars `WHATSAPP_INVOICE_TEMPLATE_NAME` / `WHATSAPP_PAYMENT_TEMPLATE_NAME` /
`WHATSAPP_INVOICE_TEMPLATE_LANGUAGE`, defaulting to `invoice_notification` / `payment_notification`
/ `en_US`). If you used those exact defaults, nothing else to configure - just try "Resend via
WhatsApp" on an invoice or payment again once its template shows **Approved** in WhatsApp Manager.

## What this does NOT fix

- The recipient still needs to be a valid WhatsApp number. If you're still on the test phone
  number (not yet verified/live), you're also still limited to the test number's allowed-recipient
  list (see the "131030 Recipient phone number not in allowed list" issue) until you complete
  Step 2 (Production setup) / Step 3 (Business verification) in the Meta dashboard.
- Access tokens from the "Try it out" test flow still expire roughly every 24 hours regardless of
  the template - see `infrastructure/.env`'s `WHATSAPP_ACCESS_TOKEN` and regenerate as needed until
  you set up a permanent System User token.
