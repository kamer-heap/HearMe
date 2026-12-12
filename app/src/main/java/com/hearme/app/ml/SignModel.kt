package com.hearme.app.ml

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.exp

/**
 * A trained sign classifier: a small neural network (multi-layer perceptron) exported by
 * tools/sign_training/train_sign_model.py as assets/sign_model.json.
 *
 * Input: [SignFeatures.sequenceFeatures] (378 numbers describing ~0.7 s of hand movement).
 * Output: one probability per label. A label "_none" (recommended in the training data:
 * random hand movement / no sign) means "not a supported sign".
 *
 * Runs in plain Kotlin (a few thousand multiplications per prediction), so no extra ML library is
 * needed. This is a real trained model: it only knows the signs it was trained on.
 */
class SignModel private constructor(
    val labels: List<String>,
    val window: Int,
    private val mean: FloatArray,
    private val scale: FloatArray,
    private val layers: List<Layer>,
) {
    private class Layer(val w: Array<FloatArray>, val b: FloatArray, val activation: String)

    val inputSize: Int get() = mean.size

    /** Probabilities per label (same order as [labels]). */
    fun predict(features: FloatArray): FloatArray {
        require(features.size == inputSize) { "expected $inputSize features, got ${features.size}" }
        var x = FloatArray(inputSize) { i -> (features[i] - mean[i]) / (if (scale[i] == 0f) 1f else scale[i]) }
        for (layer in layers) {
            val out = layer.b.copyOf()
            for (i in x.indices) {
                val xi = x[i]
                if (xi == 0f) continue
                val row = layer.w[i]
                for (j in out.indices) out[j] += xi * row[j]
            }
            x = when (layer.activation) {
                "relu" -> FloatArray(out.size) { if (out[it] > 0f) out[it] else 0f }
                "tanh" -> FloatArray(out.size) { kotlin.math.tanh(out[it]) }
                "softmax" -> softmax(out)
                "logistic" -> FloatArray(out.size) { 1f / (1f + exp(-out[it])) }
                else -> out // identity
            }
        }
        return x
    }

    companion object {
        const val ASSET = "sign_model.json"
        const val NONE_LABEL = "_none"

        fun isAvailable(context: Context): Boolean =
            runCatching { context.assets.list("")?.contains(ASSET) == true }.getOrDefault(false)

        /** Loads assets/sign_model.json, or returns null (with the reason) if missing or invalid. */
        fun load(context: Context): Result<SignModel> = runCatching {
            val text = context.assets.open(ASSET).bufferedReader().use { it.readText() }
            parse(text)
        }

        fun parse(json: String): SignModel {
            val o = JSONObject(json)
            require(o.optString("format") == "hearme-sign-mlp-1") { "unknown model format" }
            require(o.optString("feature") == SignFeatures.FEATURE_NAME) { "model was trained on different features" }
            val labels = o.getJSONArray("labels").let { a -> List(a.length()) { a.getString(it) } }
            val mean = o.getJSONArray("mean").toFloats()
            val scale = o.getJSONArray("scale").toFloats()
            val layersJson = o.getJSONArray("layers")
            val layers = List(layersJson.length()) { k ->
                val l = layersJson.getJSONObject(k)
                val w = l.getJSONArray("W")
                Layer(Array(w.length()) { w.getJSONArray(it).toFloats() }, l.getJSONArray("b").toFloats(), l.getString("activation"))
            }
            require(mean.size == SignFeatures.SEQUENCE_SIZE) { "model expects ${mean.size} features" }
            require(layers.last().b.size == labels.size) { "label count does not match the model" }
            return SignModel(labels, o.optInt("window", SignFeatures.WINDOW), mean, scale, layers)
        }

        private fun JSONArray.toFloats() = FloatArray(length()) { getDouble(it).toFloat() }

        fun softmax(v: FloatArray): FloatArray {
            val m = v.maxOrNull() ?: 0f
            val e = FloatArray(v.size) { exp(v[it] - m) }
            val s = e.sum()
            return FloatArray(v.size) { e[it] / s }
        }

        /** "thank_you" -> "Thank you" */
        fun displayLabel(label: String): String =
            label.replace('_', ' ').trim().replaceFirstChar { it.uppercase() }
    }
}
