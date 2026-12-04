# Changelog

All notable changes to Tapcard (Android) are documented here.
Format: [Keep a Changelog](https://keepachangelog.com).

## [1.7.0] — 2026-12-04 · versionCode 7

Brings the Android app level with iOS 1.7.0 (and the 1.6.9 fix).

### Added
- **About tab** in place of the Settings tab: the app icon, name, version, what
  Tapcard does, the developer (Tertiary Infotech Academy Pte Ltd), the website and
  the privacy policy. Its **Feedback** form takes a Title ("A short subject") and a
  Message, then **Send via WhatsApp** (+65 8866 6375) or **Send via Email**
  (enquiry@tertiaryinfotech.com, subject "Tapcard feedback: <title>"); the app
  version is added to the note. About and Feedback are no longer in Settings.
- **Settings gear on every tab** (Cards, Contacts, Planner, Analytics, About).
  Tabs are now Cards, Contacts, Planner, Analytics and About, as on iOS; scanning
  opens from the camera buttons on Cards and Contacts.
- **The scanned business card is shown on the contact**: at the top of the
  contact's form (tap for full screen, pinch to zoom) and as a thumbnail in the
  Contacts list. It is stored with your Tapcard account
  (`/api/mobile/contacts/{id}/card-image`), so it is there on a new phone, on iOS
  and on the website; this phone keeps a copy. A failed upload is retried on the
  next Contacts refresh.
- **Stay signed in** (Settings → Security): every time you open the app, or 3,
  7 (default) or 30 days. When it runs out you unlock with your fingerprint or
  face, or sign in again. With biometric unlock on, the app now asks only when the
  time is up; people who already used it start on "Every time" until they choose.
- **Categories for contacts**: Work, Personal, Business, Clients and Investors, or
  your own. Tap categories on a contact's form ("New" adds one), filter Contacts
  with the category bar, and add, rename, reorder or delete them (the slider
  button). Renaming or deleting updates every contact in it. The list syncs with
  your account (`contactTags`), so the web and iOS show the same.
- **The contact form** has Person (Name, Position), Company (Company name, Office
  no., Website with an open button), Reach them (Email, Mobile, WhatsApp with "Same
  as mobile", LinkedIn, Address), Categories and **Opportunities** (the notes;
  details a re-scan replaced are listed under it). It replaces the old add/edit
  dialogs.
- **Call, WhatsApp and Email buttons** at the top of a contact; long-press a
  contact in the list for the same. Call asks mobile or office when both are set;
  WhatsApp opens a chat with the WhatsApp number, or the mobile.
- **WhatsApp fills itself in from the mobile** (never the office line): on scanned
  cards, new and edited contacts, and once on your own card (clearing it afterwards
  is respected).
- **Profile photo button on your card** (Cards tab): Use my LinkedIn photo, Choose
  photo, Paste image URL or Remove, saved straight to the card. "Use my LinkedIn
  photo" signs in to LinkedIn inside the app (a Custom Tab) the first time and
  comes straight back (`tapcard://linkedin`); after that it works in one tap. If
  LinkedIn isn't switched on yet, the app says so and offers Choose photo. A card
  with no photo tries the LinkedIn photo quietly, at most once a day.
- **Custom designs are shown as Custom**: a card with its own banner reads
  "Custom" (with a thumbnail) in Settings → Card design, and the design grid leads
  with a selected "Custom" tile. Picking a template switches back to its artwork in
  one save.

### Changed
- **Scanning someone you already have updates them instead of adding a
  duplicate.** A capture is matched against your contacts and leads by email, then
  phone, then full name (a saved contact beats a lead). The match opens with the
  new details filled in and the replaced values kept under Opportunities; "Save as
  a new contact instead" is there when the match is wrong. A matched lead moves into
  Contacts. QR scans and "Save" on a lead check for duplicates too.
- **Analytics is a tab**: Views, Taps, Leads and Contacts tiles, a "Last 30 days"
  row with the same four, views/taps/leads per card, and events by the server's
  names.

### Fixed
- **A card save no longer blanks fields it did not touch** (iOS 1.6.9). Saves sent
  the whole card, so a copy missing the photo or LinkedIn link erased them on the
  server. A save now sends only the fields that changed, and two saves in a row keep
  each other's result.
- A degree or abbreviation on a card ("Grad.Dip", "B.Sc", "Pte.Ltd") is no longer
  read as the website; a website needs http, www. or a real domain ending. Websites
  such as abc.com.sg are read whole.
- Removing a contact's last category now clears it on the server.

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
