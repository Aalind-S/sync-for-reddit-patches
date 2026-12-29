package app.mix.extension.syncforreddit.feeds;

public final class HackerNewsMarkdownTest {
    public static void main(String[] args) {
        check("Example<p><pre><code>List&lt;String&gt; names;</code></pre>",
                "Example\n\n    List<String> names;");
        check("<pre><code>&lt;i&gt;literal&lt;/i&gt;\n  &amp;lt; $1 \\</code></pre>",
                "    <i>literal</i>\n      &lt; $1 \\");
        check("<pre><code>first</code></pre><p>See <i>this</i><pre><code>last</code></pre>",
                "    first\n\nSee *this*\n\n    last");
        check("Intro<p><a href='https://example.org'>example</a> &amp; more",
                "Intro\n\n[example](https://example.org) & more");
        check("<pre><code></code></pre>", "");
        check(null, "");
        System.out.println("Hacker News Markdown code and prose passed.");
    }

    private static void check(String html, String expected) {
        String actual = HackerNewsMarkdown.fromHtml(html);
        if (!expected.equals(actual)) throw new AssertionError("Expected [" + expected + "] but got [" + actual + "]");
    }
}
