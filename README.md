# ICTO-PMS (Preventive Maintenance System)

A professional Android application designed for the **Information and Communications Technology Office (ICTO)** at **Western Philippines University** to streamline asset inventory management and preventive maintenance tracking.

## 🚀 Key Features

- **Inventory Management**: Track office assets with detailed technical specifications.
- **QR Code Scanning**: Rapidly identify equipment using the integrated Google Code Scanner.
- **Bulk Excel Import**: Effortlessly populate the database using existing supply office Excel records.
- **Preventive Maintenance Logs**: Schedule and record maintenance activities with technician signatures and status tracking.
- **Modern UI/UX**: Designed with official office colors (Blue, Green, Yellow) and Material 3 principles.
- **Firebase Backend**: Real-time data synchronization with secure authentication and cloud storage.

## 🛠️ Tech Stack

- **Language**: Kotlin
- **UI Framework**: Jetpack Compose
- **Database/Auth**: Firebase Firestore & Firebase Authentication
- **Imaging**: Google ML Kit (Barcode Scanning)
- **File Handling**: Apache POI (Excel Parsing)

## 📦 Setup & Installation

1. Clone this repository.
2. Place your `google-services.json` in the `app/` directory.
3. Enable **Email/Password Authentication** and **Cloud Firestore** in your Firebase Console.
4. Deploy the included security rules and composite indexes (`firestore.rules`, `storage.rules`, and `firestore.indexes.json`) via Firebase CLI:
   ```bash
   firebase deploy --only firestore:rules,firestore:indexes,storage
   ```
   Never use open rules (`allow read, write: if request.auth != null;`) in production.
5. Build and run the app on an Android device (Min SDK 29).

## 📄 License
Internal use only for WPU-ICTO.
