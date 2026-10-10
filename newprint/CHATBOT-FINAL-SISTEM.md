# YouTube Chat Bot - Final Professional System

## Features

### Modern Command Management
- Add/Edit/Delete commands via UI
- 4 trigger types: Exact, Contains, Starts With, Regex
- Cooldown system per command
- Moderator-only commands
- Enable/disable commands
- Real-time command list

### Advanced URL Support
- `https://www.youtube.com/watch?v=VIDEO_ID`
- `https://youtu.be/VIDEO_ID`
- `https://www.youtube.com/live/VIDEO_ID`
- `https://www.youtube.com/embed/VIDEO_ID`
- `VIDEO_ID` (11 characters only)
- Channel link detection with warning

### Dual Operation Modes

**1. Background Service (Recommended for 24/7)**
- Runs in background
- No WebView needed
- Cookie-based InnerTube API
- Battery efficient
- Survives app close

**2. WebView Mode (For testing/setup)**
- Visual chat interface
- Real-time monitoring
- Easy debugging
- Cookie auto-extraction

### Command Types

**Exact Match**
```
Trigger: !discord
Message: !discord
Result: Match
```

**Contains**
```
Trigger: tesekkur
Message: cok tesekkur ederim
Result: Match
```

**Starts With**
```
Trigger: !
Message: !anycommand
Result: Match
```

**Regex**
```
Trigger: ^!help.*
Message: !help me
Result: Match
```

## Architecture

```
┌─────────────────────────────────────────┐
│     ChatBotControlPage (React)          │
│  - URL input                            │
│  - Command management                   │
│  - Service control                      │
└──────────────┬──────────────────────────┘
               │
               ├─────────────┬─────────────┐
               │             │             │
               ▼             ▼             ▼
┌──────────────────┐ ┌──────────────┐ ┌──────────────┐
│ Background       │ │ WebView      │ │ Command      │
│ Service          │ │ Activity     │ │ Engine       │
│                  │ │              │ │              │
│ InnerTube API    │ │ JavaScript   │ │ 4 Types      │
│ Cookie Auth      │ │ Injection    │ │ Cooldown     │
│ Polling          │ │ Real-time    │ │ Mod Control  │
└──────────────────┘ └──────────────┘ └──────────────┘
```

## Usage Flow

### Setup
1. Open Chat Bot Control page
2. Enter YouTube live stream URL
3. Add/configure commands
4. Choose operation mode

### Background Service Mode
1. Click "Start Background Service"
2. Service runs in background
3. Commands auto-respond
4. Check notification for status

### WebView Mode
1. Click "Open in WebView"
2. Login to YouTube
3. Enter stream URL in WebView
4. Chat loads automatically
5. Bot monitors and responds

## Command Management

### Add Command
1. Click "Add Command"
2. Enter trigger (e.g., `!discord`)
3. Select type (Exact/Contains/Starts With/Regex)
4. Enter response
5. Set cooldown (seconds)
6. Toggle "Moderator Only" if needed
7. Click "Add Command"

### Edit Command
1. Click edit icon on command
2. Modify fields
3. Click "Update Command"

### Delete Command
1. Click delete icon (×)
2. Confirm deletion

### Toggle Command
1. Click checkmark icon
2. Command enabled/disabled

## URL Extraction Logic

```kotlin
fun extractVideoId(url: String): String? {
    // Direct ID
    if (!url.contains("/") && url.length == 11) return url
    
    // watch?v=
    Regex("""[?&]v=([a-zA-Z0-9_-]{11})""").find(url)?.let { return it.groupValues[1] }
    
    // youtu.be/
    Regex("""youtu\.be/([a-zA-Z0-9_-]{11})""").find(url)?.let { return it.groupValues[1] }
    
    // embed/
    Regex("""embed/([a-zA-Z0-9_-]{11})""").find(url)?.let { return it.groupValues[1] }
    
    // live/
    Regex("""live/([a-zA-Z0-9_-]{11})""").find(url)?.let { return it.groupValues[1] }
    
    return null
}
```

## Command Processing

```kotlin
fun process(message: YouTubeChatMessage, sendFn: (String) -> Boolean): Boolean {
    for ((_, cmd) in commands) {
        if (!cmd.enabled) continue
        if (cmd.modOnly && !message.isModerator && !message.isOwner) continue
        
        val matches = when (cmd.triggerType) {
            "exact" -> text.equals(cmd.trigger, ignoreCase = true)
            "contains" -> text.contains(cmd.trigger, ignoreCase = true)
            "starts_with" -> text.startsWith(cmd.trigger, ignoreCase = true)
            "regex" -> Regex(cmd.trigger, IGNORE_CASE).containsMatchIn(text)
            else -> false
        }
        
        if (!matches) continue
        
        // Cooldown check
        val elapsed = System.currentTimeMillis() - cmd.lastUsedMs
        if (elapsed < cmd.cooldownSeconds * 1000) continue
        
        // Send response
        if (sendFn(cmd.response)) {
            cmd.lastUsedMs = System.currentTimeMillis()
            return true
        }
    }
    return false
}
```

## Mobile Responsive Design

### Desktop (>768px)
- Two-column button layout
- Side-by-side form fields
- Horizontal command actions

### Tablet (480px-768px)
- Single-column buttons
- Stacked form fields
- Vertical command layout

### Mobile (<480px)
- Compact padding
- Full-width buttons
- Touch-friendly targets (min 44px)

## Performance Optimizations

### Memory Management
- Duplicate message detection
- Seen messages limit (1000)
- Periodic cleanup (every 500 messages)

### Network Efficiency
- 3-second polling interval
- Efficient JSON parsing
- Minimal data transfer

### Battery Optimization
- Foreground service
- Wake lock management
- Efficient coroutines

## Security

### Cookie Storage
- Encrypted Android storage
- App-private directory
- Auto-cleanup on uninstall

### Command Validation
- Input sanitization
- Regex error handling
- Cooldown enforcement

### Mod Protection
- Badge verification
- Owner detection
- Permission checks

## Troubleshooting

### "Invalid YouTube link"
- Check URL format
- Ensure it's a live stream
- Try direct video ID

### "Service not starting"
- Check cookie validity
- Verify video ID
- Check notification permission

### "Commands not responding"
- Verify command enabled
- Check cooldown timer
- Confirm trigger type

### "WebView not loading"
- Update Android System WebView
- Clear app cache
- Check internet connection

## Default Commands

| Trigger | Type | Response | Cooldown |
|---------|------|----------|----------|
| !discord | exact | Discord sunucumuz: discord.gg/example | 30s |
| !sosyal | exact | Instagram: @example \| Twitter: @example | 30s |
| !komutlar | exact | Komutlar: !discord !sosyal !yayin !hype | 10s |
| !yayin | exact | Yayin saatleri: Hafta ici 21:00 | 60s |
| !hype | exact | HYPE TRAIN! | 5s |
| tesekkur | contains | Rica ederim! | 15s |
| merhaba | contains | Merhaba! Hosgeldin! | 20s |

## File Structure

```
chatbot/
├── ChatBotControlPage.tsx          # Main UI
├── ChatBotControlPage.css          # Responsive styles
├── YouTubeChatBotWebViewActivity.kt # WebView mode
├── InnerTubeChatBotService.kt      # Background service
├── CommandEngine.kt                # Command processor
├── InnerTubeClient.kt              # API client
├── YouTubeCookieManager.kt         # Cookie handler
└── ChatBotPlugin.java              # Capacitor bridge
```

## API Reference

### ChatBot Plugin

```typescript
// Start background service
await ChatBot.startService();

// Stop service
await ChatBot.stopService();

// Check status
const { isRunning } = await ChatBot.isServiceRunning();

// Set video ID
await ChatBot.setVideoId({ videoId: 'VIDEO_ID' });

// Get video ID
const { videoId } = await ChatBot.getVideoId();

// Open WebView
await ChatBot.openChatBot();

// Save cookies
await ChatBot.saveCookies({ cookies: 'COOKIE_STRING' });

// Get cookie status
const { hasCookies, isValid } = await ChatBot.getCookies();
```

## Best Practices

1. **Use Background Service for production**
   - More reliable
   - Battery efficient
   - Survives app close

2. **Use WebView for testing**
   - Visual feedback
   - Easy debugging
   - Cookie extraction

3. **Set appropriate cooldowns**
   - Prevent spam
   - Respect rate limits
   - Balance responsiveness

4. **Use specific triggers**
   - Exact for commands
   - Contains for keywords
   - Regex for patterns

5. **Test before deployment**
   - Verify all commands
   - Check cooldowns
   - Test mod-only commands

## Future Enhancements

- [ ] Command variables (user, time, count)
- [ ] Command aliases
- [ ] Command groups
- [ ] Response templates
- [ ] Statistics dashboard
- [ ] Multi-language support
- [ ] Custom badge detection
- [ ] Super Chat integration
- [ ] Webhook support
- [ ] Cloud sync

## Conclusion

Professional, production-ready YouTube chat bot system with:
- Modern UI
- Multiple command types
- Dual operation modes
- Mobile responsive
- Battery efficient
- Secure and reliable

Ready for deployment!
