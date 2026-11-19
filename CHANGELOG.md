# Changelog

All notable changes to Tapcard (Android) are documented here.
Format: [Keep a Changelog](https://keepachangelog.com).

## [1.6.8] — 2026-11-19 · versionCode 6

Brings the Android app level with iOS 1.6.8. The version number jumps from 1.4
so both apps share one.

### Fixed
- **Saving a contact no longer fails with "Unauthorized".** Sign-in tokens last
  30 days and the app never noticed when one ran out, so every save was refused.
  The app now renews the session each time it opens (`POST /api/mobile/token/refresh`)
  and, if the session has ended anyway, returns to sign-in with "Your session has
  expired. Please sign in again." A contact being saved at that moment — scanned or
  typed — is kept and its form reopens after you sign in.
- **WhatsApp QR now scans.** It encodes `wa.me/<number>` with a short intro
  ("Hi Alfred, I have added your contact to my WhatsApp.") instead of the card page
  with `?wa=1`, which WhatsApp's own scanner rejected.

### Added
- **Appearance**: Settings → Appearance → System / Light / Dark. System is the
  default; the dark palette matches the web's.
- **Editable scanned contacts**: a scanned business card opens a pre-filled contact
  form to check and correct before saving, instead of a read-only summary. Office
  line, website and socials go into the notes.
- Scan buttons where iOS has them: the camera button on My Card asks whose card it
  is (someone else's → Contacts, yours → a digital card), and Contacts has its own
  **Scan a business card** button.
- **Edit a saved contact** (name, position, company, email, phone, WhatsApp, address,
  notes, tags), synced with the web CRM.
- **Your own WhatsApp QR**: Settings → WhatsApp QR reads your WhatsApp contact code
  from a screenshot or a pasted `wa.me/qr/…` link. The WhatsApp QR on your card is
  then the same code WhatsApp shows, so scanning adds you as a contact. Synced with
  the account, the web and iOS.
- The WhatsApp QR carries WhatsApp's mark, and WhatsApp / LinkedIn are always
  offered: if the card has no number or profile yet, the panel asks for it inline.
- **Biometric lock**: Settings → Security → unlock with fingerprint or face. Tapcard
  locks after a minute away and on every fresh start.
- Settings → **Send feedback** (WhatsApp support line), the developer link, and the
  build number beside the version.
- Card design: **Use the design's banner instead** removes a custom banner.

### Changed
- A colour scheme picked for a card also colours the contact icons and the
  **Share card** button on the card screen. "Match design" keeps them neutral.
- Deleting a published card warns that its public link stops working.

### Not on Android
- Sign in with Apple, and the Apple Intelligence features (Image Playground banner /
  photo, on-device model parsing of scanned cards) are Apple-only. Android reads
  cards with on-device ML Kit and a rule-based parser.

## [1.4] — 2026-10-15 · versionCode 5

### Added
- QR switcher on the card and share sheet: **WhatsApp** (opens a chat with you,
  routed through your card page), **LinkedIn**, **Card** link or offline **Contact**.
- Settings → **Your card**: card design picker (all 20 designs in a grid with a live
  preview), default QR code, and default country code — all synced with the web's
  /settings via `/api/mobile/settings`.
- Accent colour "Auto" swatch — follows the card design (sent to the web as "").
- Unit tests for phone-number internationalisation.

### Fixed
- WhatsApp QR / button no longer fails with "phone number shared via url is
  invalid": local numbers now get the account's country code (`96983731` →
  `6596983731`), mirroring the web's `internationalDigits`.
- vCards carry international numbers (`+65…`) so contacts saved abroad still dial.
- Saving a card no longer overrides the web design's accent with a default blue.

## [1.3] — 2026-07-28 · versionCode 4

### Added
- 20 card themes matching the web and iOS designs, including a new light "Modern"
  theme in the violet→coral brand look.
- Google sign-in, alongside email password and passwordless OTP.

### Changed
- Refreshed brand palette (vivid violet, coral and teal) across the whole app,
  matching the web redesign.
- New launcher icon and Play listing artwork on the violet→coral brand gradient.

### Fixed
- Card parsing now detects honorific-first person names, so titles like
  "Dr. Alfred Ang" are no longer mistaken for the company name.

### Play submission
- 2026-08-05: submitted 1.3 (4) to **Production**.

## [1.2] — 2026-07-28 · versionCode 3

### Changed
- Version bump for Play submission.

## [1.1] — 2026-07-21 · versionCode 2

### Added
- Sign in / sign up with email (passwordless OTP or password) to sync your cards across devices.
- Contacts hub: save scanned business cards as leads and contacts, with review/edit before saving.
- Planner: tasks and appointments to follow up with the people you meet.
- Analytics: card views, taps and lead counts for your digital card.
- NFC tap-to-share: share your card by tapping phones (host card emulation).
- QR scanning of vCard/MECARD/URL codes, in addition to OCR card capture.
- Home-screen widget showing your card's QR code.
- Email signature and virtual meeting background generators from your card.
- Settings screen with account management and app info.

### Changed
- Refreshed visual theme with new fonts (Plus Jakarta Sans, Space Grotesk) and card themes.
- Redesigned home, card detail, review and scan screens.

### Play submission
- 2026-07-21: uploaded 1.1 (2) to the existing Closed testing track (All Testers list,
  countries unchanged) and submitted for review. App access declaration updated with
  reviewer demo credentials (login now available in-app).

## [1.0] — 2026-06 · versionCode 1

### Added
- Initial release: scan a paper business card with on-device OCR, build your digital
  business card, and share it as a QR vCard.

### Play submission
- Initial closed-testing submission (All Testers, Singapore).
