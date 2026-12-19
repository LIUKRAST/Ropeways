Features
- With Create Aeronautics installed, Ropeways no longer has its own creative tab: its items are in the Aeronautics tab, in a Ropeways section
- Added the Cable Observer: it goes on a cable like the Cable Car Printer and gives a redstone signal while a Cable Grip passes through it
- Added the Cable Signal Link: a Redstone Link attached to a bullwheel or sheave that sends its signal along the cable line, at any distance and without loading the chunks in between. A transmitter keeps its last signal on the line while its station is unloaded

Fixes
- Long cables are now drawn even when the wheel at the other end is too far away to be loaded. Before, a cable was only visible while the chunks at both ends of the span were loaded, so long spans could disappear or never show up. Cables that already exist start showing this way once both ends have been loaded together one time
- Bullwheels that only bend the cable slightly, such as the guide wheels inside a station, now pick the side the cable really runs on. Before, the side was chosen from the wheel centres, so with big wheels close together the cable could pass over a wheel instead of under it. Cables on existing lines may switch side on these wheels
- Guide bullwheels that the cable passes straight through, such as those in a station between the return wheel and the exit sheave, no longer depend on the direction the cable was laid. Before, the same station could get the cable under the wheels on one line and over them on the mirrored line
- Fixed a crash when joining a world with cable cars nearby
