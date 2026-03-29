# 🔐 SecureVault — Password Manager

A secure desktop password manager built with Java and Swing.

## Features
- 🔒 Master password login with SHA-256 hashing
- 🛡️ AES-256 encrypted vault
- ➕ Add, edit, delete password entries
- 🔍 Live search across all entries
- 📋 Copy password to clipboard (auto-clears in 30s)
- 🎲 Random password generator with strength meter
- 👁️ Show/hide password toggle
- ⏱️ Auto-lock after 2 minutes of inactivity
- 💾 Manual vault backup
- 🚫 Login lockout after 5 failed attempts

## Requirements
- Java 17 or higher

Check your Java version:
\```
java --version
\```

Download Java from: https://www.java.com

## How to Run

**Windows:**
Double-click `run.bat`

Or from terminal:
\```
javac -d out src/*.java
java -cp out PasswordManagerGUI
\```

## First Time Setup
1. Run the app
2. You will be asked to create a master password
3. This password encrypts everything — don't forget it!

## Project Structure
\```
PasswordManager/
├── src/
│   ├── PasswordManagerGUI.java   # Main GUI
│   ├── PasswordStore.java        # AES-256 encrypted storage
│   ├── MasterAuth.java           # Login and lockout system
│   ├── PasswordGenerator.java    # Password generator
│   └── PasswordEntry.java        # Credential model
├── out/                          # Compiled files
├── data/                         # Created at runtime (not uploaded)
└── run.bat                       # Double-click to run on Windows
\```

## Security
- Passwords encrypted with AES-256
- Master password hashed with SHA-256
- Auto-locks after 2 minutes idle
- Clipboard auto-clears after 30 seconds
- Locked for 30 seconds after 5 wrong attempts

## Author
Made by Vaishnav B