# NotifiX

A neutral Android notification companion. The initial milestone is the Android app shell and reproducible APK build.

## Planned functionality
- Russian and English interface
- Telegram account sign-in on the device (phone number and Telegram code)
- Select multiple private chats
- Separate Android notification for every new incoming and outgoing message
- Background connection with a persistent foreground service

## Current status
The current source is an initial UI/build scaffold only. Telegram connectivity, TDLib integration, chat selection, and message notifications are **not implemented yet**. Do not treat this build as a working Telegram client.

## Build
Pushes to `main` and manual workflow dispatch build a debug APK using GitHub Actions. Download it from the workflow run's Artifacts section.

## Security
Never commit Telegram phone numbers, login codes, API hashes, TDLib databases, or session files. Authentication must happen locally on the Android device.
