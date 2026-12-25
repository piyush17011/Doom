# Doomed (first version, not yet built or tested)
1. Change `com.myname.doomed` in app.json.
2. `npm install` then `npx expo install --fix`
3. Connect your phone with USB debugging, then `npx expo run:android --device`
4. In the app: set a limit, allow both permissions, tap Start Hard Stop.

Not included: Reels/Shorts detection, fonts, illustrations, icon, signing and store files.
Known gap: rebooting with a changed clock can get around a lock.
Before release: remove the INTERNET permission from the release manifest.
