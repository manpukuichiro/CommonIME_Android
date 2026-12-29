#pragma once

#include <cstdint>
#include <string>
#include <string_view>

namespace commonime::utf {

static_assert(
    sizeof(wchar_t) == 2 || sizeof(wchar_t) == 4,
    "CommonIME requires a 16-bit or 32-bit wchar_t");

namespace detail {

inline bool AppendUtf8(std::uint32_t code_point, std::string& output) {
    if (code_point <= 0x7fU) {
        output.push_back(static_cast<char>(code_point));
        return true;
    }
    if (code_point <= 0x7ffU) {
        output.push_back(static_cast<char>(0xc0U | (code_point >> 6U)));
        output.push_back(static_cast<char>(0x80U | (code_point & 0x3fU)));
        return true;
    }
    if (code_point >= 0xd800U && code_point <= 0xdfffU) {
        return false;
    }
    if (code_point <= 0xffffU) {
        output.push_back(static_cast<char>(0xe0U | (code_point >> 12U)));
        output.push_back(static_cast<char>(0x80U | ((code_point >> 6U) & 0x3fU)));
        output.push_back(static_cast<char>(0x80U | (code_point & 0x3fU)));
        return true;
    }
    if (code_point <= 0x10ffffU) {
        output.push_back(static_cast<char>(0xf0U | (code_point >> 18U)));
        output.push_back(static_cast<char>(0x80U | ((code_point >> 12U) & 0x3fU)));
        output.push_back(static_cast<char>(0x80U | ((code_point >> 6U) & 0x3fU)));
        output.push_back(static_cast<char>(0x80U | (code_point & 0x3fU)));
        return true;
    }
    return false;
}

inline bool AppendWide(std::uint32_t code_point, std::wstring& output) {
    if (code_point > 0x10ffffU ||
        (code_point >= 0xd800U && code_point <= 0xdfffU)) {
        return false;
    }
    if constexpr (sizeof(wchar_t) == 2) {
        if (code_point <= 0xffffU) {
            output.push_back(static_cast<wchar_t>(code_point));
            return true;
        }
        code_point -= 0x10000U;
        output.push_back(static_cast<wchar_t>(0xd800U + (code_point >> 10U)));
        output.push_back(static_cast<wchar_t>(0xdc00U + (code_point & 0x3ffU)));
        return true;
    } else {
        output.push_back(static_cast<wchar_t>(code_point));
        return true;
    }
}

}  // namespace detail

[[nodiscard]] inline std::string Encode(std::wstring_view text) {
    std::string output;
    output.reserve(text.size() * 3U);
    for (std::size_t index = 0; index < text.size(); ++index) {
        std::uint32_t code_point = static_cast<std::uint32_t>(text[index]);
        if constexpr (sizeof(wchar_t) == 2) {
            if (code_point >= 0xd800U && code_point <= 0xdbffU) {
                if (index + 1 >= text.size()) {
                    return {};
                }
                const std::uint32_t low = static_cast<std::uint32_t>(text[++index]);
                if (low < 0xdc00U || low > 0xdfffU) {
                    return {};
                }
                code_point =
                    0x10000U + ((code_point - 0xd800U) << 10U) + (low - 0xdc00U);
            } else if (code_point >= 0xdc00U && code_point <= 0xdfffU) {
                return {};
            }
        }
        if (!detail::AppendUtf8(code_point, output)) {
            return {};
        }
    }
    return output;
}

[[nodiscard]] inline std::wstring Decode(std::string_view text) {
    std::wstring output;
    output.reserve(text.size());
    for (std::size_t index = 0; index < text.size();) {
        const auto lead = static_cast<unsigned char>(text[index]);
        std::uint32_t code_point = 0;
        std::size_t width = 0;
        std::uint32_t minimum = 0;
        if (lead <= 0x7fU) {
            code_point = lead;
            width = 1;
        } else if ((lead & 0xe0U) == 0xc0U) {
            code_point = lead & 0x1fU;
            width = 2;
            minimum = 0x80U;
        } else if ((lead & 0xf0U) == 0xe0U) {
            code_point = lead & 0x0fU;
            width = 3;
            minimum = 0x800U;
        } else if ((lead & 0xf8U) == 0xf0U) {
            code_point = lead & 0x07U;
            width = 4;
            minimum = 0x10000U;
        } else {
            return {};
        }
        if (width > text.size() - index) {
            return {};
        }
        for (std::size_t offset = 1; offset < width; ++offset) {
            const auto continuation = static_cast<unsigned char>(text[index + offset]);
            if ((continuation & 0xc0U) != 0x80U) {
                return {};
            }
            code_point = (code_point << 6U) | (continuation & 0x3fU);
        }
        if (code_point < minimum || !detail::AppendWide(code_point, output)) {
            return {};
        }
        index += width;
    }
    return output;
}

}  // namespace commonime::utf
