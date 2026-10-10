# YouTube Chat Bot - API Çözümü

## Sorun
WebView OAuth çalışmıyor - Google, WebView'ı güvenli görmüyor.

## Çözüm: YouTube Data API v3

### 1. API Key Al (ÜCRETSİZ)
1. https://console.cloud.google.com/apis/dashboard
2. Yeni proje oluştur
3. "YouTube Data API v3" aktif et
4. API key oluştur
5. Kopyala

### 2. API Kullanımı

#### Chat Mesajlarını Oku
```kotlin
GET https://www.googleapis.com/youtube/v3/liveChat/messages
?liveChatId={LIVE_CHAT_ID}
&part=snippet,authorDetails
&key={API_KEY}
```

#### Chat'e Mesaj Yaz
```kotlin
POST https://www.googleapis.com/youtube/v3/liveChat/messages
?part=snippet
&key={API_KEY}

Body:
{
  "snippet": {
    "liveChatId": "{LIVE_CHAT_ID}",
    "type": "textMessageEvent",
    "textMessageDetails": {
      "messageText": "Merhaba!"
    }
  }
}
```

#### Live Chat ID Bul
```kotlin
GET https://www.googleapis.com/youtube/v3/videos
?part=liveStreamingDetails
&id={VIDEO_ID}
&key={API_KEY}

Response:
{
  "items": [{
    "liveStreamingDetails": {
      "activeLiveChatId": "LIVE_CHAT_ID_BURAYA"
    }
  }]
}
```

### 3. Avantajlar
- ✅ OAuth gerektirmez
- ✅ API key yeterli
- ✅ Güvenilir
- ✅ Rate limit: 10,000 quota/gün (ücretsiz)
- ✅ WebView sorunları yok

### 4. Kotalar
- Chat mesajı okuma: 5 quota
- Chat mesajı yazma: 50 quota
- Video bilgisi: 1 quota
- Günlük limit: 10,000 quota
- Yani: ~200 mesaj/gün yazabilirsin

### 5. Uygulama
1. API key'i uygulamaya ekle
2. OkHttp ile API çağrıları yap
3. Polling ile mesajları oku (5 saniyede bir)
4. Komutları kontrol et
5. API ile yanıt gönder

### 6. Kod Örneği
```kotlin
class YouTubeApiChatBot(private val apiKey: String) {
    private val client = OkHttpClient()
    
    fun getLiveChatId(videoId: String): String {
        val url = "https://www.googleapis.com/youtube/v3/videos" +
                  "?part=liveStreamingDetails&id=$videoId&key=$apiKey"
        
        val request = Request.Builder().url(url).build()
        val response = client.newCall(request).execute()
        val json = JSONObject(response.body?.string() ?: "")
        
        return json.getJSONArray("items")
            .getJSONObject(0)
            .getJSONObject("liveStreamingDetails")
            .getString("activeLiveChatId")
    }
    
    fun getChatMessages(liveChatId: String): List<ChatMessage> {
        val url = "https://www.googleapis.com/youtube/v3/liveChat/messages" +
                  "?liveChatId=$liveChatId&part=snippet,authorDetails&key=$apiKey"
        
        val request = Request.Builder().url(url).build()
        val response = client.newCall(request).execute()
        // Parse JSON...
    }
    
    fun sendMessage(liveChatId: String, message: String) {
        val url = "https://www.googleapis.com/youtube/v3/liveChat/messages" +
                  "?part=snippet&key=$apiKey"
        
        val json = JSONObject().apply {
            put("snippet", JSONObject().apply {
                put("liveChatId", liveChatId)
                put("type", "textMessageEvent")
                put("textMessageDetails", JSONObject().apply {
                    put("messageText", message)
                })
            })
        }
        
        val body = RequestBody.create(
            "application/json".toMediaType(),
            json.toString()
        )
        
        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()
        
        client.newCall(request).execute()
    }
}
```

## Sonuç
WebView OAuth yerine YouTube Data API kullan. Daha güvenilir, daha kolay, OAuth gerektirmez!

Devam edeyim mi?
