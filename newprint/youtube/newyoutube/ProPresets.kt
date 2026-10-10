// ============================================================
// ProPresets.kt
// Tüm efekt preset'leri — VoiceChangerService tarafından kullanılır
// ============================================================
package com.yourapp.voicechanger.model

data class ProPreset(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val accentHex: String,
    val pitch: Float,
    val formant: Float,
    val robotize: Float,
    val distortion: Float,
    val reverb: Float,
    val echo: Float,
    val bitcrush: Float,
    val chorus: Float,
    val eqLow: Float,
    val eqLowMid: Float,
    val eqMid: Float,
    val eqHighMid: Float,
    val eqHigh: Float,
    val noiseGate: Float = 0.015f,
    val outputGain: Float = 0.85f,
    val hasAIModel: Boolean = false,
    val aiModelFile: String = ""
)

object ProPresets {

    val ALL: List<ProPreset> = listOf(
        ProPreset("optimus_prime","Optimus Prime","Cinematic","Autobot commander","#C0392B",-8f,-3f,0.82f,0.28f,0.38f,0.15f,0.12f,0.08f,1.55f,0.75f,0.82f,1.35f,0.55f,0.020f,0.88f,true,"optimus_prime.onnx"),
        ProPreset("venom","Venom","Cinematic","We are Venom","#7D3C98",-6f,-5f,0.18f,0.62f,0.72f,0.28f,0.18f,0.52f,1.90f,0.65f,0.70f,0.80f,0.38f,0.018f,0.82f,true,"venom.onnx"),
        ProPreset("darth_vader","Darth Vader","Cinematic","Sith lord helmet","#E74C3C",-5f,-2f,0.55f,0.38f,0.45f,0.08f,0.28f,0.00f,1.40f,1.20f,0.90f,0.60f,0.30f,0.025f,0.85f,true,"darth_vader.onnx"),
        ProPreset("thanos","Thanos","Cinematic","Mad Titan gravitas","#9B59B6",-7f,-5f,0.05f,0.15f,0.52f,0.18f,0.00f,0.25f,1.35f,1.10f,0.95f,0.88f,0.70f,0.015f,0.90f),
        ProPreset("terminator","Terminator","Cinematic","T-800 CPU voice","#E74C3C",-3f,-1f,0.92f,0.22f,0.18f,0.05f,0.42f,0.00f,1.20f,0.80f,0.70f,1.10f,0.80f,0.030f,0.87f),
        ProPreset("ghost_rider","Ghost Rider","Cinematic","Spirit of vengeance","#F39C12",-4f,-2f,0.38f,0.78f,0.58f,0.38f,0.08f,0.18f,1.65f,1.20f,1.10f,0.70f,0.45f,0.018f,0.80f),
        ProPreset("smaug","Smaug","Cinematic","Chiefest of calamities","#E67E22",-9f,-6f,0.04f,0.52f,0.62f,0.22f,0.00f,0.12f,2.10f,0.85f,0.70f,0.65f,0.35f,0.015f,0.82f),
        ProPreset("bane","Bane","Cinematic","CIA mask voice","#2C3E50",-4f,-2f,0.48f,0.18f,0.28f,0.08f,0.42f,0.00f,0.40f,1.40f,1.50f,0.60f,0.20f,0.020f,0.85f),
        ProPreset("alien","Xenomorph","Creature","Perfect organism","#1ABC9C",-10f,-6f,0.28f,0.48f,0.82f,0.62f,0.08f,0.52f,1.85f,0.60f,0.55f,0.45f,0.28f,0.015f,0.78f),
        ProPreset("predator","Predator","Creature","Yautja hunter","#2ECC71",-5f,-3f,0.68f,0.28f,0.38f,0.18f,0.18f,0.62f,1.50f,0.90f,0.82f,0.78f,0.42f,0.015f,0.85f),
        ProPreset("demon","Demon Lord","Creature","Infernal entity","#C0392B",-9f,-5f,0.18f,0.88f,0.92f,0.52f,0.08f,0.38f,2.00f,0.75f,0.65f,0.55f,0.28f,0.015f,0.75f),
        ProPreset("werewolf","Werewolf","Creature","Full moon howl","#D4AC0D",-4f,-2f,0.00f,0.72f,0.38f,0.10f,0.00f,0.28f,2.05f,1.10f,1.00f,0.65f,0.40f,0.015f,0.82f),
        ProPreset("orc","Orc Warchief","Creature","For the Horde","#8B4513",-6f,-4f,0.08f,0.40f,0.30f,0.15f,0.00f,0.20f,1.90f,1.00f,0.90f,0.70f,0.40f,0.015f,0.85f),
        ProPreset("robot","Android","Robot","Clean digital voice","#3498DB",0f,0f,1.00f,0.08f,0.08f,0.08f,0.48f,0.00f,1.00f,0.75f,0.85f,1.20f,1.15f,0.030f,0.88f),
        ProPreset("cyborg","Cyborg","Robot","Human-machine hybrid","#00BCD4",-2f,-1f,0.58f,0.18f,0.18f,0.12f,0.32f,0.18f,1.10f,0.90f,0.95f,1.10f,1.05f,0.020f,0.87f),
        ProPreset("glados","GLaDOS","Robot","Aperture Science AI","#F1C40F",3f,1f,0.78f,0.04f,0.28f,0.18f,0.22f,0.12f,0.75f,0.80f,1.00f,1.25f,1.35f,0.020f,0.88f,true,"glados.onnx"),
        ProPreset("hal9000","HAL 9000","Robot","I'm sorry Dave","#FF0000",1f,0f,0.62f,0.02f,0.15f,0.05f,0.18f,0.05f,0.60f,0.90f,1.10f,1.20f,0.90f,0.020f,0.90f),
        ProPreset("radio","Radio AM","Radio","AM static filter","#E67E22",0f,0f,0.28f,0.38f,0.00f,0.00f,0.58f,0.00f,0.15f,1.30f,1.50f,0.55f,0.05f,0.040f,0.85f),
        ProPreset("walkie","Walkie Talkie","Radio","Field comms squelch","#27AE60",0f,0f,0.18f,0.48f,0.00f,0.04f,0.68f,0.00f,0.10f,1.45f,1.55f,0.45f,0.05f,0.050f,0.82f),
        ProPreset("telephone","Telephone","Radio","1970s handset","#D35400",0f,1f,0.08f,0.28f,0.00f,0.00f,0.75f,0.00f,0.08f,1.65f,1.45f,0.35f,0.04f,0.040f,0.80f),
        ProPreset("underwater","Underwater","Environ","Deep ocean pressure","#2980B9",-2f,-3f,0.00f,0.08f,0.92f,0.72f,0.00f,0.62f,1.20f,0.70f,0.45f,0.20f,0.05f,0.015f,0.82f),
        ProPreset("cave","Cave","Environ","Cavern echo chamber","#95A5A6",0f,0f,0.00f,0.08f,1.00f,0.92f,0.00f,0.15f,1.00f,0.85f,0.90f,0.75f,0.60f,0.015f,0.78f),
        ProPreset("stadium","Stadium","Environ","50k seat arena","#F39C12",0f,0f,0.00f,0.00f,0.95f,0.62f,0.00f,0.08f,1.10f,1.00f,0.95f,0.88f,0.80f,0.015f,0.80f),
        ProPreset("chipmunk","Chipmunk","Cartoon","Alvin pitch up","#E74C3C",10f,6f,0.00f,0.00f,0.08f,0.00f,0.00f,0.08f,0.65f,0.80f,1.10f,1.20f,1.35f,0.015f,0.90f),
        ProPreset("giant","Giant","Cartoon","Fee fi fo fum","#8E44AD",-12f,-8f,0.00f,0.18f,0.52f,0.28f,0.00f,0.18f,2.20f,0.70f,0.60f,0.50f,0.30f,0.015f,0.80f),
        ProPreset("helium","Helium","Cartoon","Balloon gas","#1ABC9C",12f,8f,0.00f,0.00f,0.00f,0.00f,0.00f,0.00f,0.55f,0.75f,1.05f,1.15f,1.40f,0.015f,0.92f),
        ProPreset("female","Voice Shift F","Shift","Feminine formant","#E91E8C",5f,4f,0.00f,0.00f,0.08f,0.00f,0.00f,0.08f,0.80f,0.90f,1.05f,1.10f,1.15f,0.015f,0.90f),
        ProPreset("male","Voice Shift M","Shift","Masculine formant","#2196F3",-4f,-3f,0.00f,0.00f,0.08f,0.00f,0.00f,0.08f,1.40f,1.00f,0.90f,0.85f,0.80f,0.015f,0.90f),
        ProPreset("whisper","Ghost Whisper","Shift","Ethereal phantom","#BDC3C7",2f,1f,0.12f,0.08f,0.82f,0.52f,0.04f,0.72f,0.55f,0.75f,0.85f,1.00f,1.10f,0.015f,0.75f),
        ProPreset("evil_laugh","Evil Villain","Shift","Supervillain theatrics","#9B59B6",-3f,-2f,0.08f,0.28f,0.72f,0.42f,0.08f,0.28f,1.30f,0.90f,0.85f,0.95f,0.65f,0.015f,0.83f)
    )

    private val index: Map<String, ProPreset> = ALL.associateBy { it.id }

    fun findById(id: String): ProPreset? = index[id]

    val categories: List<String> =
        listOf("All") + ALL.map { it.category }.distinct()

    fun byCategory(cat: String): List<ProPreset> =
        if (cat == "All") ALL else ALL.filter { it.category == cat }
}
