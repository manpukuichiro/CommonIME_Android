#include <jni.h>
#include <android/asset_manager_jni.h>
#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>
#include <algorithm>
#include <iterator>
#include <memory>
#include <span>
#include <stdexcept>
#include "core/ConversionSession.h"
#include "core/RomajiComposer.h"
#include "core/Utf.h"
namespace {
using namespace commonime;
std::wstring wide(JNIEnv* env, jstring value) {
    if (!value) return {};
    auto data = env->GetStringChars(value, nullptr);
    if (!data) throw std::runtime_error("String allocation failed");
    std::wstring result;
    const auto length = env->GetStringLength(value);
    for (int i = 0; i < length; ++i) {
        uint32_t cp = data[i];
        if (cp >= 0xd800 && cp <= 0xdbff && i+1 < length && data[i+1] >= 0xdc00 && data[i+1] <= 0xdfff)
            cp = 0x10000 + ((cp - 0xd800) << 10) + (data[++i] - 0xdc00);
        result.push_back(static_cast<wchar_t>(cp));
    }
    env->ReleaseStringChars(value, data);
    return result;
}
std::u16string utf16(std::wstring_view text) {
    std::u16string result;
    for (uint32_t cp : text) {
        if (cp <= 0xffff) result.push_back(static_cast<char16_t>(cp));
        else { cp -= 0x10000; result.push_back(0xd800 + (cp >> 10)); result.push_back(0xdc00 + (cp & 1023)); }
    }
    return result;
}
// Uncompressed assets (noCompress "bin") are mapped from the APK and shared
// page cache instead of copied to the native heap; compressed ones fall back.
struct Asset {
    std::unique_ptr<AAsset, decltype(&AAsset_close)> file{nullptr, AAsset_close};
    std::vector<std::byte> copy;
    std::span<const std::byte> bytes;
    Asset(AAssetManager* manager, const char* name) {
        file.reset(AAssetManager_open(manager, name, AASSET_MODE_BUFFER));
        if (!file) throw std::runtime_error("Dictionary asset missing");
        const auto length = static_cast<size_t>(AAsset_getLength64(file.get()));
        if (!AAsset_isAllocated(file.get())) {
            if (const auto* mapped = static_cast<const std::byte*>(AAsset_getBuffer(file.get()))) {
                bytes = {mapped, length};
                return;
            }
        }
        copy.resize(length);
        size_t offset = 0;
        while (offset < copy.size()) {
            int read = AAsset_read(file.get(), copy.data() + offset, copy.size() - offset);
            if (read <= 0) throw std::runtime_error("Dictionary asset truncated");
            offset += read;
        }
        file.reset();
        bytes = copy;
    }
};
// Read-only file mapping for extracted dictionary and language model binaries.
struct MappedFile {
    void* addr = MAP_FAILED;
    size_t length = 0;
    std::span<const std::byte> bytes;
    explicit MappedFile(const std::string& path) {
        int fd = ::open(path.c_str(), O_RDONLY);
        if (fd < 0) throw std::runtime_error("Model file missing");
        struct stat st{};
        if (::fstat(fd, &st) != 0 || st.st_size <= 0) {
            ::close(fd);
            throw std::runtime_error("Model file empty");
        }
        length = static_cast<size_t>(st.st_size);
        addr = ::mmap(nullptr, length, PROT_READ, MAP_PRIVATE, fd, 0);
        ::close(fd);
        if (addr == MAP_FAILED) throw std::runtime_error("Model file mmap failed");
        bytes = {static_cast<const std::byte*>(addr), length};
    }
    MappedFile(const MappedFile&) = delete;
    MappedFile& operator=(const MappedFile&) = delete;
    ~MappedFile() {
        if (addr != MAP_FAILED && addr != nullptr) ::munmap(addr, length);
    }
};
struct Engine {
    MappedFile dictionary, language;
    Asset reranker, neural, transformer, topic;
    KanaKanjiConverter converter;
    CandidateLearning learning;
    ConversionSession session;
    std::vector<ConversionCandidate> preview;
    std::wstring preview_reading, preview_context, preview_romaji;
    Engine(AAssetManager* assets, const std::string& learning_path,
           const std::string& dictionary_path, const std::string& language_path) :
        dictionary(dictionary_path),
        language(language_path),
        reranker(assets, "models/commonime-reranker.bin"),
        neural(assets, "models/commonime-neural-reranker.bin"),
        transformer(assets, "models/commonime-transformer-reranker.bin"),
        topic(assets, "models/commonime-topic-embeddings.bin"),
        learning(learning_path, L"Android") {
        if (!converter.Reset(dictionary.bytes) || !converter.ResetLanguageModel(language.bytes) ||
            !converter.ResetReranker(reranker.bytes) || !converter.ResetNeuralReranker(neural.bytes) ||
            !converter.ResetTransformerReranker(transformer.bytes) ||
            !converter.ResetTopicEmbeddings(topic.bytes))
            throw std::runtime_error("Dictionary/model validation failed");
        (void)learning.Refresh();
    }
};
void fail(JNIEnv* env, const char* message) {
    if (!env->ExceptionCheck()) env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), message);
}
}
extern "C" JNIEXPORT jlong JNICALL
Java_com_manpukuichiro_commonime_NativeEngine_create(
    JNIEnv* env, jobject, jobject assets, jstring learning_path,
    jstring dictionary_path, jstring language_path) {
    try {
        return reinterpret_cast<jlong>(new Engine(
            AAssetManager_fromJava(env, assets),
            utf::Encode(wide(env, learning_path)),
            utf::Encode(wide(env, dictionary_path)),
            utf::Encode(wide(env, language_path))));
    }
    catch (const std::exception& e) { fail(env, e.what()); return 0; }
}
extern "C" JNIEXPORT void JNICALL
Java_com_manpukuichiro_commonime_NativeEngine_destroy(JNIEnv*, jobject, jlong handle) { delete reinterpret_cast<Engine*>(handle); }
extern "C" JNIEXPORT jobjectArray JNICALL
Java_com_manpukuichiro_commonime_NativeEngine_execute(JNIEnv* env, jobject, jlong handle, jint action,
    jstring input, jstring preceding, jint value, jboolean private_mode, jstring raw) {
    try {
        auto& e = *reinterpret_cast<Engine*>(handle);
        auto reading = wide(env, input), context = wide(env, preceding), romaji = wide(env, raw);
        auto* learning = private_mode ? nullptr : &e.learning;
        std::vector<ConversionCandidate> extra;
        bool use_extra = false;
        bool use_live_whole = false;
        switch (action) {
        case 0:
            e.session.Clear(); e.preview_reading = reading; e.preview_context = context; e.preview_romaji = romaji;
            e.preview = e.converter.Convert(reading, context);
            if (learning) learning->ReorderCached(reading, e.preview, context);
            e.preview = e.converter.Suggest(reading, std::move(e.preview), romaji, !romaji.empty(), context);
            KanaKanjiConverter::PromoteLiteralKatakana(reading, e.preview);
            if (learning && reading.size() >= 2 && reading.size() <= 10) {
                auto learned_preds = learning->PredictPrefixCached(reading, 2);
                std::size_t insert_at = (std::min)(e.preview.size(), std::size_t{2});
                for (auto& pred : learned_preds) {
                    if (std::ranges::find(e.preview, pred.text, &ConversionCandidate::text) == e.preview.end()) {
                        e.preview.insert(e.preview.begin() + static_cast<std::ptrdiff_t>(insert_at++), std::move(pred));
                    }
                }
            }
            break;
        case 1:
            if (e.preview_reading != reading || e.preview_context != context || e.preview_romaji != romaji) e.preview.clear();
            e.session.BeginFromPreview(reading, e.converter, learning, context,
                e.preview.empty() ? L"" : e.preview.front().text, e.preview, romaji);
            if (value >= 0) e.session.SelectVisibleCandidate(value);
            break;
        case 2: e.session.SelectCandidate(value < 0 ? -1 : 1); break;
        case 3: if (value >= 0) e.session.SelectVisibleCandidate(value); break;
        case 4: e.session.MoveActiveSegment(-1); break;
        case 5: e.session.MoveActiveSegment(1); break;
        case 6: e.session.AdjustActiveBoundary(-1); break;
        case 7: e.session.AdjustActiveBoundary(1); break;
        case 8: e.session.CycleCandidateFilter(1); break;
        case 9: e.session.BeginPrediction(reading, e.converter, learning); break;
        case 10: e.session.Clear(); e.preview.clear(); e.preview_reading.clear(); e.preview_context.clear(); e.preview_romaji.clear(); break;
        case 11: if (!private_mode) e.session.LearnSelectedCandidates(); break;
        case 12: e.session.Begin(reading, e.converter, learning, context); break;
        case 13: e.converter.SetEarlyCorrectionSlot(value > 0 ? static_cast<std::size_t>(value) : 0); break;
        case 15: extra = e.converter.PrefixCandidates(reading, context); use_extra = true; break;
        case 16:
            // A word assembled from a leading part and the rest: learn it for the whole reading.
            if (learning && !reading.empty() && !context.empty()) {
                const LearnedCandidate joined{reading, context, L""};
                (void)learning->Learn(std::span<const LearnedCandidate>(&joined, 1));
            }
            break;
        case 14:
            // Next-word suggestions for committed text; never reused as a reading preview.
            e.session.Clear(); e.preview_reading = L"\x1e"; e.preview_context.clear(); e.preview_romaji.clear();
            e.preview = e.converter.PredictNext(context);
            break;
        case 17:
            // Live conversion: preserve locked prefix segments and re-segment the tail.
            e.preview.clear(); e.preview_reading.clear(); e.preview_context.clear(); e.preview_romaji.clear();
            if (e.session.UpdateLive(reading, e.converter, learning, context, value != 0) && value != 0) {
                e.session.FocusLastMeaningfulSegment();
            }
            break;
        case 18:
            // Finalize any unconverted live tail and learn explicitly edited segments before commit.
            e.preview.clear(); e.preview_reading.clear(); e.preview_context.clear(); e.preview_romaji.clear();
            if (!reading.empty() && (!e.session.IsActive() || e.session.Reading() != reading)) {
                e.session.UpdateLive(reading, e.converter, learning, context, true);
            }
            if (!private_mode && e.session.IsActive()) {
                e.session.LearnSelectedCandidates();
            }
            break;
        case 19:
            // Learn explicitly edited segments within the leading prefix before auto-committing it.
            if (!private_mode && e.session.IsActive() && value > 0) {
                e.session.LearnLeadingSegments(static_cast<std::size_t>(value));
            }
            break;
        case 20: {
            // Whole-reading live conversion: keep the entire reading as one unit until
            // commit or explicit segment editing, while exposing segment summaries for
            // delete prefix preservation and long-clause auto-commit.
            e.session.Clear();
            e.preview_reading = reading;
            e.preview_context = context;
            e.preview_romaji = romaji;
            auto is_clause_delim = [](wchar_t ch) noexcept {
                switch (ch) {
                case L'、': case L'。': case L'，': case L'．':
                case L'！': case L'？': case L'!': case L'?':
                case L'；': case L';': case L'：': case L':':
                case L'（': case L'）': case L'(': case L')':
                case L'「': case L'」': case L'『': case L'』':
                case L'【': case L'】': case L'・': case L'…':
                case L'　': case L' ': case L'\n': case L'\r':
                    return true;
                default:
                    return false;
                }
            };
            bool has_delim = false;
            for (const wchar_t ch : reading) {
                if (is_clause_delim(ch)) {
                    has_delim = true;
                    break;
                }
            }
            std::wstring preferred_whole;
            if (has_delim) {
                std::wstring running_context = context;
                std::size_t pos = 0;
                while (pos < reading.size()) {
                    if (is_clause_delim(reading[pos])) {
                        preferred_whole.push_back(reading[pos]);
                        running_context.push_back(reading[pos]);
                        ++pos;
                        continue;
                    }
                    std::size_t end = pos;
                    while (end < reading.size() && !is_clause_delim(reading[end])) {
                        ++end;
                    }
                    const std::wstring_view clause =
                        std::wstring_view(reading).substr(pos, end - pos);
                    auto clause_cands = e.converter.Convert(clause, running_context);
                    if (!clause_cands.empty() && learning) {
                        learning->ReorderCached(clause, clause_cands, running_context);
                    }
                    const std::wstring piece =
                        clause_cands.empty() ? std::wstring(clause) : clause_cands.front().text;
                    preferred_whole.append(piece);
                    running_context.append(piece);
                    pos = end;
                }
            }
            e.preview = e.converter.Convert(reading, context);
            if (!preferred_whole.empty()) {
                auto found = std::ranges::find(e.preview, preferred_whole, &ConversionCandidate::text);
                if (found != e.preview.end()) {
                    if (found != e.preview.begin()) {
                        std::rotate(e.preview.begin(), found, std::next(found));
                    }
                } else {
                    ConversionCandidate assembled;
                    assembled.text = preferred_whole;
                    e.preview.insert(e.preview.begin(), std::move(assembled));
                }
            }
            if (learning) learning->ReorderCached(reading, e.preview, context);
            e.preview = e.converter.Suggest(reading, std::move(e.preview), romaji, !romaji.empty(), context);
            KanaKanjiConverter::PromoteLiteralKatakana(reading, e.preview);
            if (learning && reading.size() >= 2 && reading.size() <= 10) {
                auto learned_preds = learning->PredictPrefixCached(reading, 2);
                std::size_t insert_at = (std::min)(e.preview.size(), std::size_t{2});
                for (auto& pred : learned_preds) {
                    if (std::ranges::find(e.preview, pred.text, &ConversionCandidate::text) == e.preview.end()) {
                        e.preview.insert(e.preview.begin() + static_cast<std::ptrdiff_t>(insert_at++), std::move(pred));
                    }
                }
            }
            use_live_whole = true;
            break;
        }
        case 21:
            // Forget all learned entries (any context) for (reading, surface=context).
            if (!reading.empty() && !context.empty()) {
                (void)e.learning.Forget(reading, context);
            }
            e.preview.clear(); e.preview_reading.clear(); e.preview_context.clear(); e.preview_romaji.clear();
            break;
        case 22:
            // Clear all learned history from memory and disk.
            (void)e.learning.ClearAll();
            e.session.Clear(); e.preview.clear(); e.preview_reading.clear(); e.preview_context.clear(); e.preview_romaji.clear();
            break;
        case 23:
            // Refresh learned history from disk (e.g. after settings reset).
            (void)e.learning.Refresh();
            e.preview.clear(); e.preview_reading.clear(); e.preview_context.clear(); e.preview_romaji.clear();
            break;
        default: throw std::runtime_error("Unknown conversion action");
        }
        const bool active = e.session.IsActive();
        std::wstring display = active ? e.session.DisplayText() : reading;
        auto range = e.session.ActiveDisplayRange();
        std::size_t active_seg = e.session.ActiveSegmentIndex();
        std::size_t seg_count = e.session.SegmentCount();
        std::size_t selected_idx = e.session.VisibleSelectedCandidateIndex();
        std::wstring encoded_segments;
        auto append_segment = [&](std::size_t s16, std::size_t e16, std::wstring_view text, bool locked) {
            if (!encoded_segments.empty()) encoded_segments.push_back(L'\x1f');
            encoded_segments.append(std::to_wstring(s16));
            encoded_segments.push_back(L'\t');
            encoded_segments.append(std::to_wstring(e16));
            encoded_segments.push_back(L'\t');
            encoded_segments.append(text);
            encoded_segments.push_back(L'\t');
            encoded_segments.push_back(locked ? L'1' : L'0');
        };
        if (use_live_whole) {
            const bool held = !e.preview.empty() &&
                ConversionSession::ShouldHoldLiveKana(reading, e.preview.front());
            if (held) {
                auto kana = std::ranges::find(e.preview, reading, &ConversionCandidate::text);
                if (kana != e.preview.end()) {
                    std::rotate(e.preview.begin(), kana, std::next(kana));
                } else {
                    e.preview.insert(e.preview.begin(), {reading, 0, {}, 0, kCandidateUiKana});
                }
                KanaKanjiConverter::PromoteLiteralKatakana(reading, e.preview);
                display = reading;
            } else {
                display = e.preview.empty() ? reading : e.preview.front().text;
            }
            range = {0, display.size()};
            active_seg = 0;
            seg_count = reading.empty() ? 0 : 1;
            selected_idx = 0;
            const auto reading_len16 = utf16(reading).size();
            if (held || reading.empty() || reading.size() <= 4) {
                if (!reading.empty()) append_segment(0, reading_len16, display, false);
            } else {
                const auto rsegs = e.converter.SegmentReading(reading, context);
                std::size_t covered = 0;
                std::wstring joined;
                for (const auto& rs : rsegs) {
                    if (rs.length == 0 || rs.start != covered || rs.length > reading.size() - rs.start) {
                        covered = 0;
                        break;
                    }
                    covered += rs.length;
                    joined.append(rs.text.empty() ? std::wstring_view(reading).substr(rs.start, rs.length)
                                                  : std::wstring_view(rs.text));
                }
                if (covered == reading.size() && (joined == display || rsegs.size() > 6)) {
                    for (const auto& rs : rsegs) {
                        const auto s16 = utf16(std::wstring_view(reading).substr(0, rs.start)).size();
                        const auto e16 = utf16(std::wstring_view(reading).substr(0, rs.start + rs.length)).size();
                        const std::wstring_view stext = rs.text.empty()
                            ? std::wstring_view(reading).substr(rs.start, rs.length)
                            : std::wstring_view(rs.text);
                        append_segment(s16, e16, stext, false);
                    }
                } else {
                    append_segment(0, reading_len16, display, false);
                }
            }
        } else if (active) {
            const std::wstring_view session_reading = e.session.Reading();
            const auto summaries = e.session.SegmentSummaries();
            for (const auto& summary : summaries) {
                const auto start16 = utf16(session_reading.substr(0, summary.reading_start)).size();
                const auto end16 = utf16(session_reading.substr(0, summary.reading_end)).size();
                append_segment(start16, end16, summary.text, summary.locked);
            }
        }
        auto candidates = use_extra ? extra : active ? e.session.VisibleActiveCandidates() : e.preview;
        std::vector<std::wstring> output{display,
            std::to_wstring(utf16(std::wstring_view(display).substr(0, range.first)).size()),
            std::to_wstring(utf16(std::wstring_view(display).substr(0, range.first + range.second)).size()),
            std::to_wstring(active_seg), std::to_wstring(seg_count),
            std::to_wstring(selected_idx), std::to_wstring(static_cast<int>(e.session.ActiveFilter())),
            std::move(encoded_segments)};
        for (const auto& c : candidates) { output.push_back(c.text); output.push_back(std::to_wstring(c.ui_flags)); output.push_back(c.corrected_reading); }
        auto array = env->NewObjectArray(output.size(), env->FindClass("java/lang/String"), nullptr);
        for (size_t i = 0; i < output.size(); ++i) {
            auto converted = utf16(output[i]);
            auto string = env->NewString(reinterpret_cast<const jchar*>(converted.data()), converted.size());
            env->SetObjectArrayElement(array, i, string); env->DeleteLocalRef(string);
        }
        return array;
    } catch (const std::exception& e) { fail(env, e.what()); return nullptr; }
}

extern "C" JNIEXPORT jobjectArray JNICALL
Java_com_manpukuichiro_commonime_RomajiInput_compose(JNIEnv* env, jobject, jstring raw, jstring value, jboolean deleting) {
    try {
        commonime::RomajiComposer composer;
        for (auto ch : wide(env, raw)) composer.Push(ch);
        if (deleting) composer.Pop();
        else for (auto ch : wide(env, value)) composer.Push(ch);
        const std::wstring values[]{composer.CorrectionInput(), composer.CurrentText(), composer.FinalizedHiragana()};
        auto result = env->NewObjectArray(3, env->FindClass("java/lang/String"), nullptr);
        for (int i = 0; i < 3; ++i) {
            auto converted = utf16(values[i]);
            auto string = env->NewString(reinterpret_cast<const jchar*>(converted.data()), converted.size());
            env->SetObjectArrayElement(result, i, string); env->DeleteLocalRef(string);
        }
        return result;
    } catch (const std::exception& e) { fail(env, e.what()); return nullptr; }
}
