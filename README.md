# cyberDEX 🐧

Android-to-Android screen mirroring prototype with local Wi-Fi video streaming.

## Wi-Fi alpha (0.3.0)

1. Connect both Android devices to the same Wi-Fi network.
2. On the receiver, tap **Receber transmissão**. Keep it open; it shows the local Wi-Fi IP, port 5000 and a temporary six-digit pairing code.
3. On the sender, tap **Transmitir tela**, approve Android's screen-capture prompt, enter the receiver IP and the six-digit code.
4. Keep the sender's foreground notification active while streaming. Tap **Parar receptor** to end the session.

### Implemented in this alpha

- Screen capture through Android MediaProjection.
- H.264 hardware encoding/decoding through MediaCodec.
- Local TCP transport with low-delay socket configuration.
- Six-digit session pairing.
- PBKDF2-derived session key, HMAC-SHA256 pairing proof and AES-256-GCM authenticated encryption for the video stream.
- Resolution capped at 1280 pixels wide; initial encoder target 30 FPS / 2 Mbps.
- No cloud service or external server.

### Known limitations

- This is an early alpha. It has passed the Android Gradle build, but still needs real-device interoperability and latency testing.
- Pairing code is temporary and short; keep the devices on a trusted local network. Online retry throttling and stronger pairing UX are still needed.
- No automatic device discovery, adaptive bitrate/FPS, audio capture, or robust reconnection yet.
- USB data transport is not implemented yet. USB host/device roles and hardware support vary; a cable alone does not create a video input.
- MediaProjection and AVC codec support vary by Android version and device. Some Android 5 devices may not expose a usable AVC decoder.

## Compatibility

Minimum SDK: Android 5.0 (API 21). JDK 17, Android Gradle Plugin 8.6.1, Gradle 8.7.
