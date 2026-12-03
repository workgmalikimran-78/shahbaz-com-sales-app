# WhatsApp Invoice Notification: Message Template Setup

## Why this is needed

WhatsApp's Cloud API enforces a **24-hour customer service window**: a business can only send a
free-form text or document message to a customer who has messaged that business number within the
last 24 hours. Invoice notifications in this app are always **business-initiated** (the customer
never messages first), so a free-form send fails almost every time with error `131047`
("Re-engagement message").

The only reliable way to message a customer outside that window is a **pre-approved message
template**. The backend (`WhatsAppBusinessApiSender`) now always sends invoice notifications as a
template message - see [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) Phase 7. Until the
template below is created and **approved** by Meta, every WhatsApp invoice send (automatic, on
posting a sale, and the manual "Resend via WhatsApp" button) will fail - that is expected, not a
bug.

## Template to create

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

## After approval

No code or redeploy is needed - the backend already reads the template name/language from config
(`app.notifications.whatsapp.invoice-template-name` / `-language`, env vars
`WHATSAPP_INVOICE_TEMPLATE_NAME` / `WHATSAPP_INVOICE_TEMPLATE_LANGUAGE`, both defaulting to
`invoice_notification` / `en_US`). If you used those exact defaults, nothing else to configure -
just try "Resend via WhatsApp" on an invoice again once the template shows **Approved** in
WhatsApp Manager.

## What this does NOT fix

- The recipient still needs to be a valid WhatsApp number. If you're still on the test phone
  number (not yet verified/live), you're also still limited to the test number's allowed-recipient
  list (see the "131030 Recipient phone number not in allowed list" issue) until you complete
  Step 2 (Production setup) / Step 3 (Business verification) in the Meta dashboard.
- Access tokens from the "Try it out" test flow still expire roughly every 24 hours regardless of
  the template - see `infrastructure/.env`'s `WHATSAPP_ACCESS_TOKEN` and regenerate as needed until
  you set up a permanent System User token.
