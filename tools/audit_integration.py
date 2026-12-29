"""Offline source checks for the integration branch. No Gradle, APK or network."""
from collections import Counter, defaultdict
from graphlib import TopologicalSorter
from pathlib import Path
import re
from xml.etree import ElementTree

root = Path(__file__).resolve().parents[1]
src = root / "patches/src/main/kotlin"
files = {f: f.read_text(encoding="utf-8") for f in src.rglob("*.kt")}
symbols = defaultdict(set)
edges = defaultdict(set)
uses = defaultdict(set)
names = {}
definitions = {}
for f, text in files.items():
    package = re.search(r"(?m)^package (\S+)", text)
    if not package:
        continue
    package = package[1]
    for match in re.finditer(r"(?m)^(?:(?:private|internal|public) )?(?:val|object|fun) (\w+)", text):
        symbols[match[1]].add(package + "." + match[1])
    # Only literal declarations and direct dependencies. Factory arguments are not expanded.
    for m in re.finditer(r"(?m)^(?:(?:private|internal|public) )?val (\w+)\s*=\s*(?:bytecodePatch|resourcePatch|patch|\w+Patch)\s*[(\{]", text):
        body = re.split(r"(?m)^}", text[m.start():], maxsplit=1)[0]
        definitions[package + "." + m[1]] = (package, f, body)
        title = re.match(r'[^({]*\(\s*name\s*=\s*"([^"]+)"', body)
        if title and "$" not in title[1]:
            assert title[1] not in names, title[1]
            names[title[1]] = "false" if re.search(r"default\s*=\s*false", body.split(") {")[0]) else "true"

for symbol, (package, f, body) in definitions.items():
    imports = {alias or path.split(".")[-1]: path for path, alias in
               re.findall(r"(?m)^import ([\w.]+)(?: as (\w+))?", files[f])}
    def resolve(name):
        return imports.get(name, name if "." in name else package + "." + name)
    body = re.sub(r"(?m)^\s*//.*$", "", body)
    for group in re.findall(r"(?m)^\s*dependsOn\(([^)]*)\)", body):
        for arg in group.split("(")[0].split(","):
            ref = arg.strip().split("(")[0]
            if not ref or ref == "resourcePatch":
                continue
            target = resolve(ref)
            if target == "app.morphe.patches.all.misc.string.replaceStringPatch":
                print("External Morphe factory", target)
            elif target not in symbols[ref.split(".")[-1]]:
                print("Inspect dependency", symbol, target)
            edges[symbol].add(target)
    for fp in re.findall(r"\b(\w+Fingerprint)\.method\b", body):
        uses[resolve(fp)].add(symbol)

list(TopologicalSorter(edges).static_order())
catalog = dict(re.findall(r"(?m)^\| ([^|\n]+) \| [^|\n]+ \| (true|false) \|", (root / "PATCHES.md").read_text(encoding="utf-8")))
print(len(definitions), "declarations,", sum(map(len, edges.values())), "direct edges, no cycles")
print(len(catalog), "inventory rows,", len(names), "literal titles")
for name in sorted(catalog.keys() | names.keys()):
    if name not in names and any(f'name = "{name}"' in t for t in files.values()):
        print("Factory title", name)
        continue
    if name == "Hacker News Feed" and any("fun customFeedPatch(" in t and "default = false" in t for t in files.values()):
        names[name] = "false"
    if catalog.get(name) != names.get(name):
        print("Inspect title/default", name, catalog.get(name), names.get(name))
for key, owners in sorted(uses.items()):
    if len(owners) > 1:
        print("Shared", key.split(".")[-1], *sorted(o.split(".")[-1] for o in owners))


# Custom switches should exist only with the owning patch and should have a runtime reader.
switch_keys = Counter(key for code in files.values() for key in
                      re.findall(r'featureSwitch\(\s*"(morphe_feature_[a-z_]+)"', code))
repeated = sorted(key for key, count in switch_keys.items() if count > 1)
assert not repeated, f"Feature switches declared more than once: {repeated}"
extension = root / "extensions/syncforreddit/src/main/java"
runtime_keys = {key for f in extension.rglob("*.java") for key in
                re.findall(r'\bflag\(\s*"(morphe_feature_[a-z_]+)"', f.read_text(encoding="utf-8"))}
assert set(switch_keys) == runtime_keys, (
    f"Feature switches without runtime readers: {sorted(set(switch_keys) - runtime_keys)}. "
    f"Runtime keys without feature switches: {sorted(runtime_keys - set(switch_keys))}"
)

# Standalone settings pages must use one key per row. Intentional copies on other pages
# share the active preferences and are checked page by page.
screens = root / "patches/src/main/resources/reddit/sync/settings/xml"
for screen in sorted(screens.glob("*.xml")):
    preferences = ElementTree.parse(screen)
    keys = Counter(row.attrib["{http://schemas.android.com/apk/res/android}key"]
                   for row in preferences.iter()
                   if "{http://schemas.android.com/apk/res/android}key" in row.attrib)
    assert all(count == 1 for count in keys.values()), f"Duplicate preference key in {screen.name}"
print(len(switch_keys), "feature switches have distinct declarations and matching runtime keys")


# Every generated submenu needs a native fragment that Android can recreate by class name.
menu = next(code for path, code in files.items() if path.name == "SyncUpScreenPatch.kt")
menu_sections = menu.split("private enum class MenuSection", 1)[1].split("\n}", 1)[0]
topics = re.findall(r"(?m)^    [A-Z_]+\(", menu_sections)
details_limit = int(re.search(r"MOST_DETAIL_PAGES = (\d+)", menu)[1])
screen_source = next(extension.rglob("SyncUpScreen.java")).read_text(encoding="utf-8")
fragment_table = screen_source.split("GROUPS = {", 1)[1].split("};", 1)[0]
slots = list(map(int, re.findall(r"Group(\d+)\.class", fragment_table)))
fragment_modes = [(int(number), int(mode)) for number, mode in re.findall(
    r"class Group(\d+) extends SyncUpScreen \{\s+@Override protected int which\(\) \{ return (\d+); }",
    screen_source,
)]
assert slots == list(range(1, len(slots) + 1)), "Morphe submenu fragment order does not match screen IDs"
assert fragment_modes == [(slot, slot) for slot in slots], "Morphe submenu fragments load the wrong layout"
assert len(slots) >= details_limit + len(topics) + 1, "Morphe settings can generate more menus than Sync can open"
print(len(topics), "Morphe topics and credits fit the native submenu slots")


# The native General screen already indexes the shared Haptics switch. The separate index
# uses the advanced page's trigger keys and destination while omitting that switch.
haptics = next(code for path, code in files.items() if path.name == "HapticsPatch.kt")
assert re.search(r"GatheredSettings\.searchOn\(\s*SEARCH_XML,.*?reference = SCREEN_REFERENCE", haptics, re.S)
assert 'files = listOf("res/xml/$SCREEN_XML.xml", "res/xml/$SEARCH_XML.xml")' in haptics
haptics_index = haptics.split('document("res/xml/$SEARCH_XML.xml").use', 1)[1].split(
    'document("res/xml/cat_general.xml").use', 1
)[0]
assert "TRIGGERS.forEach" in haptics_index and "SETTING_KEY" not in haptics_index
print("Haptics search indexes the General switch once and links triggers to Advanced haptics")


# Optional gestures must be selected before their rows can appear in either surface.
for trigger, owner in {
    "PICTURE_DRAG": "PictureDragPatch.kt",
    "NAVIGATION_PILL": "NavigationPillPatch.kt",
    "BACK_GESTURE": "ExtendedPredictiveBackPatch.kt",
}.items():
    code = next(code for path, code in files.items() if path.name == owner)
    assert f"OptionalHapticTrigger.{trigger}.markInstalled()" in code
    assert f"OptionalHapticTrigger.{trigger}.key" in haptics
haptics_finalize = haptics.split("    finalize {", 1)[1].split("\n}\n", 1)[0]
assert "OptionalHapticTrigger.missingKeys()" in haptics_finalize
assert "listOf(SCREEN_XML, SEARCH_XML)" in haptics_finalize
assert 'it.getAttribute("android:key") in missing' in haptics_finalize
print("Optional haptics rows and search entries share the installed-patch filter")


# General owns the floating bar search result. Glass keeps a copy for its UI only, so a
# build without the floating bar cannot expose the setting from the Glass search index.
glass = next(code for path, code in files.items() if path.name == "GlassLookPatch.kt")
floating_bar = next(code for path, code in files.items() if path.name == "FloatingBarPatch.kt")
assert 'private const val BAR_KEY = "sync_up_bar_glass"' in glass
assert 'private const val KEY = "sync_up_bar"' in floating_bar
assert 'row.setAttribute("android:key", "${KEY}_glass")' in floating_bar
assert 'GatheredSettings.searchOn(SEARCH_XML, "Glass", ICON, reference = SCREEN_REFERENCE)' in glass
glass_index = glass.split('document("res/xml/$SEARCH_XML.xml").use', 1)[1].split(
    "// Glass's colors", 1
)[0]
assert 'it.getAttribute("android:key") == BAR_CATEGORY' in glass_index
assert "bar.parentNode.removeChild(bar)" in glass_index
assert '"res/xml/$SEARCH_XML.xml"' in glass.split("Styles.add(", 1)[1].split("GatheredSettings.searchOn", 1)[0]
print("Glass search keeps the shared floating bar setting at its installed source")


# Local automatic backups create and prune files through the same captured document tree.
auto_backup = next(extension.rglob("AutoBackup.java")).read_text(encoding="utf-8")
local_write = auto_backup.split("private static boolean writeOne(", 1)[1].split("static String asText(", 1)[0]
local_prune = auto_backup.split("private static void prune(", 1)[1].split("// endregion", 1)[0]
assert "DocumentFile.fromTreeUri(context, tree)" in local_write
assert 'folder.createFile("text/plain", named + SUFFIX)' in local_write
assert "prune(folder, keeping);" in local_write and "folder.listFiles()" in local_prune
assert "h8.a.a()" not in local_prune and "SyncUpSettings." not in local_prune
assert local_write.index("source != t7.z.g(ASKING)") < local_write.index("folder.createFile")
assert "writeOne(scheduledAccount)" in auto_backup and "noteWritten(scheduledAccount," in auto_backup
print("Local backup uses one settings source and document tree for writing and cleanup")


# Online picture results must be validated on delivery, before anything can cache or draw them.
ai_pictures = next(extension.rglob("AiPatterns.java")).read_text(encoding="utf-8")
online_guard = ai_pictures.split("private static boolean wantedOnline(", 1)[1].split(
    "private static void runOnline(", 1
)[0]
for check in ("current(view) == picture", "picture.onlineGeneration == generation",
              "service.equals(AiSettings.service())", "tapped || AiSettings.onlineByItself()"):
    assert check in online_guard, f"Missing AI online result guard: {check}"
online_delivery = ai_pictures.split("private static void runOnline(", 1)[1].split(
    "private static final class Upload", 1
)[0].split("MAIN.post(() -> {", 1)[1]
assert online_delivery.index("wantedOnline(still, picture") < online_delivery.index("known.online = verdict")
assert online_delivery.index("!still.isAttachedToWindow()") < online_delivery.index("render(still, picture)")
assert "service.equals(known.onlineFrom) ? known.online : null" in ai_pictures
print("AI online delivery checks the active image, request and provider before caching or drawing")


# The draft may reuse the uploaded MP4 after a definite refusal. Ambiguous writes must
# keep the marker consumed so a transport failure cannot cause a duplicate comment.
video_comments = next(extension.rglob("VideoComments.java")).read_text(encoding="utf-8")
video_submission = video_comments.split("public static Response submit(", 1)[1].split(
    "private static Response posted(", 1
)[0]
claimed = video_submission.index("RedditMediaUpload.claim(marker)")
sent = video_submission.index("WebUploads.comment(")
ambiguous = video_submission.index("catch (WebUploads.CommentUnconfirmed")
rejected = video_submission.index("catch (IOException | JSONException")
assert claimed < sent < ambiguous < rejected
assert "allowRetry(" not in video_submission[:rejected]
assert video_submission.count("RedditMediaUpload.allowRetry(marker, video)") == 1
print("MP4 drafts regain their attachment only after a definite submission failure")


# A successful HTML replay must never be published by the video cache writer or
# returned to playback or first-frame extraction as a cached video.
wayback = next(extension.rglob("WaybackArchive.java")).read_text(encoding="utf-8")
video_writer = wayback.split("private static void saveInBackground(", 1)[1].split("public static boolean confirmedMiss", 1)[0]
assert video_writer.index('response.header("Content-Range") != null') < video_writer.index("saveFile(")
assert video_writer.index("isVideo(type)") < video_writer.index("saveFile(")
cached_video = wayback.split("public static byte[] cachedVideoBody(", 1)[1].split("private static MediaType cachedType", 1)[0]
assert cached_video.index("!isVideo(cachedType(stored, split))") < cached_video.index("Arrays.copyOfRange")
assert "if (videoOnly && !isVideo(type)) return null;" in wayback.split("private static Response cachedFile(", 1)[1]
media_fallback = next(extension.rglob("MediaFallbackInterceptor.java")).read_text(encoding="utf-8")
for call in ("replayVideo(url, probe)", "replayVideo(video, original)", "fetchVideo(candidate, request)",
             "cachedVideoBody(videoUrl)", "replayVideo(replayUrl,"):
    assert "WaybackArchive." + call in media_fallback, f"Missing video-only Wayback call: {call}"
print("Wayback playback, posters and background caching reject non-video responses")


# Thumbnail and gallery lookups share the album cache. Never publish a miss over
# images already published by another request, and keep failures retryable.
imgur_album = next(extension.rglob("ImgurAlbum.java")).read_text(encoding="utf-8")
album_lookup = imgur_album.split("static List<JSONObject> imagesOf(", 1)[1].split("private static List<JSONObject> live(", 1)[0]
empty_album = album_lookup.split("synchronized (cache) {", 1)[1]
cached_result = empty_album.index("List<JSONObject> recovered = cache.get(albumId)")
use_images = empty_album.index("return recovered;")
failed_lookup = empty_album.index("throw failure;")
write_miss = empty_album.index("cache.put(albumId, images);")
assert cached_result < use_images < failed_lookup < write_miss
print("Imgur album misses preserve concurrently recovered images")


# A failed forced RedGifs refresh must not leave the refused token eligible for reuse.
redgifs_tokens = (extension / "app/mix/extension/shared/fixes/redgifs/RedgifsTokenManager.java").read_text(encoding="utf-8")
redgifs_refresh = redgifs_tokens.split("boolean forceRefresh)", 1)[1].split("public static String getEmulatedOAuthResponseBody", 1)[0]
assert (redgifs_refresh.index("synchronized (tokenMap)") <
        redgifs_refresh.index("if (forceRefresh) tokenMap.remove(userAgent)") <
        redgifs_refresh.index("RedgifsToken token = tokenMap.get(userAgent)") <
        redgifs_refresh.index("String accessToken = getToken(chain, userAgent)") <
        redgifs_refresh.index("tokenMap.put(userAgent, token)"))
print("RedGifs evicts a refused token before attempting its replacement")


# A restored feed anchor must belong to the account and feed that produced it.
feed_position = next(extension.rglob("FeedPosition.java")).read_text(encoding="utf-8")
assert "CurrentAccount.name()" in feed_position and "((VerticalPostsFragment) feed).B3()" in feed_position
assert "bundle.putString(SCOPE, scope)" in feed_position
assert "scope.equals(bundle.getString(SCOPE))" in feed_position
settle_feed = feed_position.split("private static void settle(", 1)[1].split("private static List<Bundle>", 1)[0]
assert settle_feed.index("!state.scope.equals(scopeOf(feed))") < settle_feed.index("fromBundles(feed, state.scope)")
assert settle_feed.index("listOf(feed) != list") < settle_feed.index("manager.D1(landed)")
print("Feed position anchors are scoped to the current account, feed and view")


# Validate pasted addresses before offering the native link route. Preserve URL encoding.
search_links = next(extension.rglob("SearchLinks.java")).read_text(encoding="utf-8")
link_for = search_links.split("public static String linkFor(", 1)[1].split("public static boolean isLink(", 1)[0]
for address in ('text', '"https://www.reddit.com/" + reddit.group(1)', '"https://" + text'):
    assert f"return checkedUrl({address});" in link_for
assert "URI uri = new URI(candidate);" in link_for and "uri.getRawAuthority() == null" in link_for
assert "? candidate : null;" in link_for and "y7.b.b(context, link);" in search_links
print("Search validates pasted addresses and hands their original URL encoding to Sync")
