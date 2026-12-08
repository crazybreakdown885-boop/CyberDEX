# cyberDEX 🐧

**Wireless & Wired Display System** — Android screen streaming designed for broad Android compatibility and low resource usage.

## Project status

This repository contains the initial Android application foundation and visual identity. The current build is a UI/prototype milestone; end-to-end streaming, secure pairing, Wi-Fi transport, and USB transport are not yet implemented. The app must not be described as a working screen-mirroring release until those features are completed and tested on physical devices.

## Goals

- Broad Android compatibility (initial minimum: Android 5.0 / API 21).
- Sender and receiver roles in one lightweight app foundation.
- Minimal black/cyan Tux-inspired interface.
- Wireless local streaming without cloud services.
- Wired USB streaming where the devices' USB host/device roles and hardware support it.
- H.264 hardware encode/decode where available.
- Encrypted transport and low-latency buffering.
- Adaptive resolution and frame rate.

## Technical direction

- Kotlin + Android SDK.
- MediaProjection for user-authorized screen capture.
- MediaCodec for hardware video encoding/decoding.
- AES-GCM for authenticated encryption.
- Bounded in-memory ring buffers for streaming. Do not continuously write video chunks to flash storage.
- Transport abstraction so Wi-Fi and USB can share the same encoded stream pipeline.

## Build

Open the project in Android Studio with JDK 17 and Android Gradle Plugin 8.6.1. The GitHub Actions workflow builds the debug APK.

## Important USB limitation

A USB cable alone does not make an Android device a video input. Direct USB streaming requires a supported USB host/accessory arrangement and compatible APIs/drivers on both devices. This project will use data transfer over USB, not HDMI/DisplayPort Alt Mode.
