# Recovered frontend assets

The following locally served images were recovered from the interrupted Phase 1 work. The bundled JPEG copies were resized and recompressed. Preserve the listed attribution and the same image license when publishing those copies or further adaptations.

| Local assets | Original and creator | License |
| --- | --- | --- |
| `jaipur.jpg`, `jaipur-small.jpg` | [Hawa Mahal – Jaipur](https://commons.wikimedia.org/wiki/File:Hawa_Mahal_-_Jaipur.jpg), Karppanta | [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) |
| `kyoto.jpg` | [Sanneizaka near Kiyomizudera Temple at dusk](https://commons.wikimedia.org/wiki/File:Sanneizaka_%28Sannenzaka%29_near_Kiyomizudera_Temple_at_dusk.JPG), Soramimi | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |
| `venice.jpg` | [Venice seen from Rialto Bridge](https://commons.wikimedia.org/wiki/File:Venice_seen_from_Rialto_Bridge.jpg), MarcusObal | [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) |

The recovered stylesheet is Bootstrap Grid 5.3.8. The local Inter and Plus Jakarta Sans Latin subsets use the SIL Open Font License 1.1. The corresponding legal notices are bundled under `static/licenses`. Both footers link the photograph sources and licenses and note the resizing, recompression and display crops. Each Jaipur cover selects from the 700px and 1280px copies through `srcset`. The tablet size hint follows the actual gutter so a 768px viewport at 1× can use the 700px image. Both local fonts are preloaded, and the system fallback stack supplies glyphs absent from a local subset.

## Leaflet assets

Leaflet 1.9.4 JavaScript and CSS are vendored for authenticated map rendering. The [BSD 2-Clause license](../src/main/resources/static/licenses/leaflet-BSD-2-Clause.txt) accompanies the files. Base map raster tiles are remote and opt-in under the [provider policy](API_STRATEGY.md#phase-810-provider-configuration).

## Reporting and offline assets

PDF reports embed Noto Sans Regular from the upstream [Noto Fonts archive](https://github.com/notofonts/noto-fonts/tree/ffebf8c1ee449e544955a7e813c54f9b73848eac/hinted/ttf/NotoSans) under the included SIL Open Font License. The two manifest PNG icons render the existing TripCraft compass mark on the theme background.
