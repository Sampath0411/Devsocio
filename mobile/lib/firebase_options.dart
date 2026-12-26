// Firebase config for DevSocio — points at the SAME project as the web app
// (devsocio-8f0c0), so data syncs in real time across web and mobile.
//
// The projectId/apiKey below are the public web-tier values (safe to ship;
// access is gated by Firestore Security Rules). For production Android/iOS
// builds and native Google Sign-In, run `flutterfire configure` once to
// register platform apps (adds google-services.json / GoogleService-Info.plist
// and regenerates this file with per-platform appIds + SHA keys).
import 'package:firebase_core/firebase_core.dart' show FirebaseOptions;
import 'package:flutter/foundation.dart'
    show defaultTargetPlatform, kIsWeb, TargetPlatform;

class DefaultFirebaseOptions {
  static FirebaseOptions get currentPlatform {
    if (kIsWeb) return web;
    switch (defaultTargetPlatform) {
      case TargetPlatform.android:
        return android;
      case TargetPlatform.iOS:
        return ios;
      default:
        return web;
    }
  }

  static const FirebaseOptions web = FirebaseOptions(
    apiKey: 'AIzaSyCp0aAVeKzptv4HqSicEghuX8KEP4rVjFQ',
    authDomain: 'devsocio-8f0c0.firebaseapp.com',
    projectId: 'devsocio-8f0c0',
    storageBucket: 'devsocio-8f0c0.firebasestorage.app',
    messagingSenderId: '340656300838',
    appId: '1:340656300838:web:43b7a0334098736e1057e7',
    measurementId: 'G-9K4M5GTKC1',
  );

  // Android values from google-services.json (the registered Android app).
  // The appId MUST be the android: variant — using the web: appId here makes
  // Firebase.initializeApp() throw at startup (black screen in release).
  static const FirebaseOptions android = FirebaseOptions(
    apiKey: 'AIzaSyDUtaGvYM6nZVcA28hx0zK3QeYfjMG7joA',
    appId: '1:340656300838:android:2e307ebcc171971d1057e7',
    messagingSenderId: '340656300838',
    projectId: 'devsocio-8f0c0',
    storageBucket: 'devsocio-8f0c0.firebasestorage.app',
  );

  // ---------------------------------------------------------------------------
  // iOS IS NOT YET REGISTERED in the Firebase project.
  //
  // Do NOT reuse the Android appId here (it is rejected by Firebase on iOS).
  // Register an iOS app in Firebase Console (Project settings > Add app > iOS)
  // with bundle id `com.devsocio.devsocio`, download GoogleService-Info.plist
  // into ios/Runner/, and either:
  //   1. run `flutterfire configure` (recommended, regenerates this file), or
  //   2. pass the iOS values at build time:
  //        --dart-define=FIREBASE_IOS_API_KEY=...
  //        --dart-define=FIREBASE_IOS_APP_ID=1:340656300838:ios:...
  //        --dart-define=FIREBASE_IOS_SENDER_ID=340656300838
  //
  // These are intentionally empty placeholders until that is done.
  // ---------------------------------------------------------------------------
  static const String _iosApiKey =
      String.fromEnvironment('FIREBASE_IOS_API_KEY', defaultValue: '');
  static const String _iosAppId =
      String.fromEnvironment('FIREBASE_IOS_APP_ID', defaultValue: '');
  static const String _iosSenderId = String.fromEnvironment(
      'FIREBASE_IOS_SENDER_ID',
      defaultValue: '340656300838');

  static const FirebaseOptions ios = FirebaseOptions(
    apiKey: _iosApiKey,
    appId: _iosAppId,
    messagingSenderId: _iosSenderId,
    projectId: 'devsocio-8f0c0',
    storageBucket: 'devsocio-8f0c0.firebasestorage.app',
    iosBundleId: 'com.devsocio.devsocio',
  );
}
