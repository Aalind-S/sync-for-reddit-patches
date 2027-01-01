import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

class ReverseImageLinksTest {
    static class Logger {
        static void printDebug(Supplier<String> message) {}
    }

    static boolean inlineEverything() {
        return true;
    }

    static class app {
        static class mix {
            static class extension {
                static class syncforreddit {
                    static class media {
                        static class video {
                            static class RedditVideoLinkExtension {
// include extensions/syncforreddit/src/main/java/app/mix/extension/syncforreddit/media/video/RedditVideoLinkExtension.java|    private static final String HOST|    public static String fixVideoLink
                            }
                        }
                    }
                }
            }
        }
    }

    static class ReverseImageSearchLinks {
// include ui/links/ReverseImageSearchLinks.java|    public static boolean isPage|
    }

// include ui/comments/InlineCommentMediaPatch.java|    private static final String[] MEDIA_HOSTS|    private static boolean said
// include ui/comments/InlineCommentMediaPatch.java|    private static String addressOf|    /** @return Whether this address is a video
// include ui/comments/InlineCommentMediaPatch.java|    public static boolean shouldInline|

    public static void main(String[] args) {
        String image = "https://i.redd.it/abc.jpeg";
        String escapedImage = "https%3A%2F%2Fi.redd.it%2Fabc.jpeg";
        for (String page : new String[] {
                "https://tineye.com/search?url=" + image,
                "https://lens.google.com/uploadbyurl?url=" + escapedImage,
                "https://www.google.com/searchbyimage?image_url=" + image,
                "https://saucenao.com/search.php?url=" + image,
                "https://iqdb.org/?url=" + image,
                "https://yandex.com/images/search?rpt=imageview&url=" + image,
                "https://www.bing.com/images/search?view=detailv2&iss=sbi&q=imgurl:" + image,
        }) {
            assert !shouldInline(false, page) : page;
            assert !shouldInline(true, page) : page;
        }
        for (String media : new String[] {
                image,
                "https://i.redd.it/abc.jpeg?width=640&s=123",
                "https://example.com/a.png?from=https://example.com/page",
                "https://www.bing.com/images/abc.jpg?url=" + image,
                "https://wsrv.nl/?url=" + image,
                "https://tineye.com.example.com/image?url=" + image,
                "https://mirror.example/video/signature/https%3A%2F%2Fcdn.example%2Fx.mp4%3Ftag%3D29",
                "https://www.reddit.com/link/post/video/asset/player",
        }) {
            assert shouldInline(false, media) : media;
        }
        assert !shouldInline(false, "https://example.com/page");
        assert !shouldInline(false, null);
        System.out.println("Reverse-image search, proxy and signed media checks passed");
    }
}
