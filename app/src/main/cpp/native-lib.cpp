#include <jni.h>
#include <string>
#include <vector>
#include <mutex>
#include <algorithm>
#include <cstdint>
#include "llama.h"

static llama_model *g_model = nullptr;
static llama_context *g_ctx = nullptr;
static llama_sampler *g_sampler = nullptr;
static std::mutex g_mutex;

static void release_locked() {
    if (g_sampler) { llama_sampler_free(g_sampler); g_sampler = nullptr; }
    if (g_ctx) { llama_free(g_ctx); g_ctx = nullptr; }
    if (g_model) { llama_model_free(g_model); g_model = nullptr; }
}

static jstring to_jstring(JNIEnv *env, const std::string &value) {
    std::vector<jchar> utf16;
    for (size_t i = 0; i < value.size();) {
        uint32_t cp = static_cast<unsigned char>(value[i++]);
        if (cp >= 0xF0) {
            cp = (cp & 0x07) << 18;
            if (i + 2 >= value.size()) break;
            cp |= (static_cast<unsigned char>(value[i++]) & 0x3F) << 12;
            cp |= (static_cast<unsigned char>(value[i++]) & 0x3F) << 6;
            cp |= (static_cast<unsigned char>(value[i++]) & 0x3F);
        } else if (cp >= 0xE0) {
            cp = (cp & 0x0F) << 12;
            if (i + 1 >= value.size()) break;
            cp |= (static_cast<unsigned char>(value[i++]) & 0x3F) << 6;
            cp |= (static_cast<unsigned char>(value[i++]) & 0x3F);
        } else if (cp >= 0xC0) {
            cp = (cp & 0x1F) << 6;
            if (i >= value.size()) break;
            cp |= (static_cast<unsigned char>(value[i++]) & 0x3F);
        }
        if (cp <= 0xFFFF) utf16.push_back(static_cast<jchar>(cp));
        else if (cp <= 0x10FFFF) {
            cp -= 0x10000;
            utf16.push_back(static_cast<jchar>(0xD800 + (cp >> 10)));
            utf16.push_back(static_cast<jchar>(0xDC00 + (cp & 0x3FF)));
        }
    }
    return env->NewString(utf16.data(), static_cast<jsize>(utf16.size()));
}

static std::string from_jstring(JNIEnv *env, jstring value) {
    if (!value) return {};
    const jchar *chars = env->GetStringChars(value, nullptr);
    if (!chars) return {};
    jsize length = env->GetStringLength(value);
    std::string out;
    out.reserve(static_cast<size_t>(length) * 3);
    for (jsize i = 0; i < length; ++i) {
        uint32_t cp = chars[i];
        if (cp >= 0xD800 && cp <= 0xDBFF && i + 1 < length) {
            uint32_t low = chars[i + 1];
            if (low >= 0xDC00 && low <= 0xDFFF) {
                cp = 0x10000 + ((cp - 0xD800) << 10) + (low - 0xDC00);
                ++i;
            }
        }
        if (cp <= 0x7F) out.push_back(static_cast<char>(cp));
        else if (cp <= 0x7FF) {
            out.push_back(static_cast<char>(0xC0 | (cp >> 6)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        } else if (cp <= 0xFFFF) {
            out.push_back(static_cast<char>(0xE0 | (cp >> 12)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        } else {
            out.push_back(static_cast<char>(0xF0 | (cp >> 18)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 12) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        }
    }
    env->ReleaseStringChars(value, chars);
    return out;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_xaka_ai_engine_NativeLlama_nativeRuntimeAvailable(JNIEnv *, jobject) {
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_xaka_ai_engine_NativeLlama_nativeLoadModel(JNIEnv *env, jobject, jstring jpath, jint ctx_size, jint threads) {
    std::lock_guard<std::mutex> lock(g_mutex);
    release_locked();
    if (ctx_size < 256 || ctx_size > 32768 || threads < 1 || threads > 16) return JNI_FALSE;
    const std::string path = from_jstring(env, jpath);
    if (path.empty()) return JNI_FALSE;
    llama_backend_init();
    llama_model_params mp = llama_model_default_params();
    g_model = llama_model_load_from_file(path.c_str(), mp);
    if (!g_model) return JNI_FALSE;
    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = static_cast<uint32_t>(ctx_size);
    cp.n_threads = threads;
    cp.n_threads_batch = threads;
    g_ctx = llama_init_from_model(g_model, cp);
    if (!g_ctx) { release_locked(); return JNI_FALSE; }
    g_sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
    if (!g_sampler) { release_locked(); return JNI_FALSE; }
    llama_sampler_chain_add(g_sampler, llama_sampler_init_temp(0.7f));
    llama_sampler_chain_add(g_sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    return JNI_TRUE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_xaka_ai_engine_NativeLlama_nativeGenerate(JNIEnv *env, jobject, jstring jprompt, jint max_tokens) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_model || !g_ctx || !g_sampler) return to_jstring(env, "Модель не загружена.");
    if (max_tokens < 1) return to_jstring(env, "Лимит ответа должен быть больше нуля.");
    const std::string prompt = from_jstring(env, jprompt);
    if (prompt.empty()) return to_jstring(env, "Запрос пустой или не удалось прочитать текст.");
    const llama_vocab *vocab = llama_model_get_vocab(g_model);
    int n = -llama_tokenize(vocab, prompt.c_str(), static_cast<int>(prompt.size()), nullptr, 0, true, true);
    if (n <= 0) return to_jstring(env, "Не удалось подготовить текст запроса.");
    std::vector<llama_token> tokens(static_cast<size_t>(n));
    int token_count = llama_tokenize(vocab, prompt.c_str(), static_cast<int>(prompt.size()), tokens.data(), n, true, true);
    if (token_count < 0) return to_jstring(env, "Ошибка токенизации запроса.");
    tokens.resize(static_cast<size_t>(token_count));
    if (tokens.empty() || tokens.size() >= llama_n_ctx(g_ctx)) return to_jstring(env, "Запрос слишком длинный для выбранного контекста.");
    llama_memory_clear(llama_get_memory(g_ctx), true);
    llama_sampler_reset(g_sampler);
    llama_batch batch = llama_batch_get_one(tokens.data(), (int)tokens.size());
    if (llama_decode(g_ctx, batch) != 0) return to_jstring(env, "Не удалось обработать запрос. Попробуй модель поменьше.");
    std::string result;
    const int safe_max_tokens = std::min(max_tokens, 1024);
    for (int i = 0; i < safe_max_tokens; ++i) {
        llama_token id = llama_sampler_sample(g_sampler, g_ctx, -1);
        if (llama_vocab_is_eog(vocab, id)) break;
        char piece[256];
        int len = llama_token_to_piece(vocab, id, piece, sizeof(piece), 0, true);
        if (len > 0) result.append(piece, len);
        batch = llama_batch_get_one(&id, 1);
        if (llama_decode(g_ctx, batch) != 0) break;
    }
    return to_jstring(env, result);
}

extern "C" JNIEXPORT void JNICALL
Java_com_xaka_ai_engine_NativeLlama_nativeRelease(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    release_locked();
}
