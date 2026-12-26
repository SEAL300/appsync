# AppSync Privacy Policy
_Last updated: December 2026_

## Summary
- AppSync compares the apps installed on two Android phones over your own local network (Wi-Fi or hotspot) and lets you send, receive, save and install apps between them.
- AppSync has no accounts and no developer servers. Your app list and app files go only to the other phone you choose to connect to, and never to the developer.

## What the app accesses
- List of installed apps: name, package name, version, size and a hash of the signing certificate. This is shown to you and sent to the phone you connect to so the two lists can be compared.
- App files (APK / split APK): read from your phone to send, save or share them, and written to the app's own folder or to the folder you pick when you receive or save them.
- Local network address: used to show the pairing code and to find the other phone on the same network.
- Settings (theme, switches, chosen folder) are stored on your phone only.

## How transfers work and their limits
- Transfers use plain HTTP inside your local network and are protected by a 6-digit pair code that is shown on the sharing phone. They are not encrypted. Use them on a network you trust, such as your own hotspot.
- Sharing runs only while you turn it on. A notification is shown while sharing or transferring, with a Stop button.

## Permissions and why
- Internet / network: to run the local server and connect to the other phone.
- See all installed apps (QUERY_ALL_PACKAGES): the core feature is comparing the apps on two phones.
- Install apps (REQUEST_INSTALL_PACKAGES): to install apps you received, only when you ask or enable automatic install.
- Notifications, foreground service (data sync) and wake lock: to keep sharing and transfers running when the screen is off, and to tell you the result.
- Optional Shizuku (sideloaded build only): if you turn it on, installs run silently through the Shizuku service that you control.

## Advertising
- AppSync shows ads from Google AdMob. Google and its partners may collect and use the advertising ID, IP address, device and app information, and ad interactions to show and measure ads.
- Where required (for example the EEA, UK and some US states) a Google consent form is shown first. You can reopen it from Settings, under Ad privacy choices. Ads load only after consent allows it.
- See how Google uses data: https://policies.google.com/technologies/ads . The version of AppSync published on GitHub contains no ads and no advertising SDK.

## Data sharing, storage and deletion
- The developer receives no data. No analytics or crash-reporting SDK is included.
- Received app files stay in the app's folder until installed (and deleted, if that option is on) or until you delete them. Uninstalling the app removes its data.
- The files you save to a folder you chose stay there until you delete them.

## Children
AppSync is not directed to children under 13.

## Changes and contact
- If this policy changes, the new version will be published at this address with a new date.
- Contact: bishoy3012@gmail.com
