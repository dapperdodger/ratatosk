# Thor tests: screens, controller and large maps

These answer spikes S1, S2 and S4 with a throwaway app, "Ratatosk Thor test". It installs next to Ratatosk and can be removed afterwards. It needs no internet and sends nothing. The code is on the local branch `spike/thor`.

The app writes down what happens as you go. At the end, tap **Share log**.

## 1. Bottom screen (S1)

1. Install and open the app. Which screen does it open on?
2. Hold the app's icon, choose the option for which screen it opens on, and pick the bottom one. Open it again.
3. With the app on the bottom screen, start a game on the top screen. Does the app stay?
4. Put the Thor to sleep and wake it. Is everything where it was?
5. Go home, then open the app again. Is it still on the bottom screen?
6. Set the icon option back to automatic, and tap **Other screen**. Does it move?

## 2. Controller (S2)

Play a game on the top screen, with the app on the bottom one. Do this once with AYN's focus lock **on** and once with it **off**.

1. Tap an empty part of the app. Does the game pause? Do the buttons still control the game?
2. Tap **Leave buttons to game**, then tap the app again. Same two questions.
3. Still in that mode, tap the keyboard test box. Does a keyboard open?
4. Tap **Take buttons**, then press some buttons and move the sticks. Do lines starting with "button" or "stick" appear?

## 3. Large maps (S4)

With the most demanding game you have running on top:

1. Tap **Map PNG**. Zoom and pan around for about 30 seconds. Is it smooth?
2. Go back and do the same with **Map JPEG**.
3. Is the game still running, without having restarted?

## Results

Emulator, 2026-12-29 (Android 17): both 10,000 × 10,000 images opened from a local file, with a peak of 134 MB for the whole app. Telephoto 0.19.0 has the calls we need to open files, set zoom and position, and convert coordinates.

Thor: waiting for Tim.
