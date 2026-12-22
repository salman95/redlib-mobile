package app.redlib.mobile.data.parser

/**
 * Pages as the polak14 fork renders them (its templates filled with sample data), including quirks
 * such as <p><div> nesting in profiles and escaped comment bodies in search results. Kept in code
 * rather than resource files so the same tests run on Android and iOS.
 */
internal object Fixtures {

    val subreddit = $$"""
<!DOCTYPE html>
<html lang="en" class="">
<head><title>Android</title></head>
<body class="card">
<nav><div id="logo"><a id="redlib" href="/"><span id="red">red</span><span id="lib">lib.</span></a></div></nav>
<main>
<div id="column_one">
	<form id="sort">
		<div id="sort_options">
			<a class="selected" href="/r/Android/hot">Hot</a>
			<a href="/r/Android/new">New</a>
			<a href="/r/Android/top">Top</a>
		</div>
	</form>
	<div id="posts">
	<hr class="sep" />
	<div class="post stickied" id="1abcde">
		<p class="post_header">
			<a class="post_subreddit" href="/r/Android">r/Android</a>
			<span class="dot">&bull;</span>
			<a class="post_author moderator" href="/u/AutoModerator">u/AutoModerator</a>
			<span class="dot">&bull;</span>
			<span class="created" title="Mon, 30 Nov 2026 10:00:00 GMT">2d ago</span>
		</p>
		<h2 class="post_title">
			<a href="/r/Android/search?q=flair_name%3A%22Weekly%22&restrict_sr=on"
				class="post_flair"
				style="color:white; background:#0079d3;"
				dir="ltr"><span>Weekly</span></a>
			<a href="/r/Android/comments/1abcde/weekly_questions_thread/">Weekly Questions Thread</a>
		</h2>
		<div class="post_score" title="152">
    152
    <span class="label"> Upvotes</span></div>
		<div class="post_body post_preview">
			<div class="md"><p>Ask your <strong>questions</strong> here.</p></div>
		</div>
		<div class="post_footer">
			<a href="/r/Android/comments/1abcde/weekly_questions_thread/" class="post_comments" title="1204 comments">1.2k comments</a>
		</div>
	</div>
	<hr class="sep" />
	<div class="post" id="1img01">
		<p class="post_header">
			<a class="post_subreddit" href="/r/Android">r/Android</a>
			<span class="dot">&bull;</span>
			<a class="post_author " href="/u/pixelfan">u/pixelfan</a>
			<span class="dot">&bull;</span>
			<span class="created" title="Wed, 02 Dec 2026 08:00:00 GMT">3h ago</span>
		</p>
		<h2 class="post_title">
			<a href="/r/Android/comments/1img01/my_new_wallpaper/">My new wallpaper</a>
		</h2>
		<div class="post_media_content">
			<a href="/img/abc123.jpg" class="post_media_image short" >
				<img width="100%" height="100%" loading="lazy" alt="Post image" src="/img/abc123.jpg"/>
			</a>
		</div>
		<div class="post_score" title="5321">
    5.3k
    <span class="label"> Upvotes</span></div>
		<div class="post_body post_preview">
		</div>
		<div class="post_footer">
			<a href="/r/Android/comments/1img01/my_new_wallpaper/" class="post_comments" title="1 comment">1 comment</a>
		</div>
	</div>
	<hr class="sep" />
	<div class="post" id="1vid01">
		<p class="post_header">
			<a class="post_subreddit" href="/r/Android">r/Android</a>
			<span class="dot">&bull;</span>
			<a class="post_author " href="/u/vlogger">u/vlogger</a>
			<span class="dot">&bull;</span>
			<span class="created" title="">5h ago</span>
		</p>
		<h2 class="post_title">
			<a href="/r/Android/comments/1vid01/hands_on/">Hands on</a> <small class="nsfw">NSFW</small> <small class="spoiler">Spoiler</small>
		</h2>
		<div class="post_media_content">
        <video class="post_media_video short" width="1280" height="720" poster="/preview/pre/poster1.jpg?width=1280" controls preload="none">
			<source src="/hls/vid123/HLSPlaylist.m3u8" type="application/vnd.apple.mpegurl" />
			<source src="/vid/vid123/DASH_720.mp4" type="video/mp4" />
		</video>
	</div>
		<div class="post_score" title="88">
    88
    <span class="label"> Upvotes</span></div>
		<div class="post_body post_preview"></div>
		<div class="post_footer">
			<a href="/r/Android/comments/1vid01/hands_on/" class="post_comments" title="12 comments">12 comments</a>
		</div>
	</div>
	<hr class="sep" />
	<div class="post" id="1gal01">
		<p class="post_header">
			<a class="post_subreddit" href="/u/photog">u/photog</a>
			<span class="dot">&bull;</span>
			<a class="post_author " href="/u/photog">u/photog</a>
			<span class="dot">&bull;</span>
			<span class="created" title="">1d ago</span>
		</p>
		<h2 class="post_title">
			<a href="/u/photog/comments/1gal01/trip_photos/">Trip photos</a>
		</h2>
	<a class="post_thumbnail" href="/u/photog/comments/1gal01/trip_photos/" rel="nofollow">
		<div style="max-width:140px;max-height:140px;">
			<img width="100%" height="100%" loading="lazy" alt="Thumbnail" src="/thumb/b/thumb1.jpg"/>
		</div>
		<span>gallery</span>
	</a>
		<div class="post_score" title="10">
    10
    <span class="label"> Upvotes</span></div>
		<div class="post_body post_preview"></div>
		<div class="post_footer">
			<a href="/u/photog/comments/1gal01/trip_photos/" class="post_comments" title="0 comments">0 comments</a>
		</div>
	</div>
	<hr class="sep" />
	<div class="post" id="1lnk01">
		<p class="post_header">
			<a class="post_subreddit" href="/r/Android">r/Android</a>
			<span class="dot">&bull;</span>
			<a class="post_author " href="/u/newsbot">u/newsbot</a>
			<span class="dot">&bull;</span>
			<span class="created" title="">7h ago</span>
		</p>
		<h2 class="post_title">
			<a href="/r/Android/comments/1lnk01/android_17_released/">Android 17 released</a>
		</h2>
	<a class="post_thumbnail no_thumbnail" href="https://www.theverge.com/android-17" rel="nofollow">
		<svg viewBox="0 0 100 106" width="140" height="53" xmlns="http://www.w3.org/2000/svg"><title>Thumbnail</title></svg>
		<span>theverge.com</span>
	</a>
		<div class="post_score" title="999">
    999
    <span class="label"> Upvotes</span></div>
		<div class="post_body post_preview"></div>
		<div class="post_footer">
			<a href="/r/Android/comments/1lnk01/android_17_released/" class="post_comments" title="345 comments">345 comments</a>
		</div>
	</div>
	</div>
	<footer>
		<a href="?sort=hot&t=&after=t3_1lnk01" accesskey="N">NEXT</a>
	</footer>
</div>
<aside>
	<details class="panel" id="subreddit" open>
		<summary id="subreddit_label">Subreddit</summary>
		<div id="top"><div>Posts</div><a href="/r/Android/wiki/index">Wiki</a></div>
		<div id="sub_meta">
			<img loading="lazy" id="sub_icon" src="/style/5x/icon.png" alt="Icon for r/Android">
			<h1 id="sub_title">Android News &amp; Discussion</h1>
			<p id="sub_name">r/Android</p>
			<p id="sub_description">Android news, reviews, tips, and discussions.</p>
			<div id="sub_details">
				<label>Members</label>
				<label>Weekly active</label>
				<div title="4,300,123">4.3m</div>
				<div title="12,345">12.3k</div>
			</div>
		</div>
	</details>
	<details class="panel" id="sidebar">
		<summary id="sidebar_label">Sidebar</summary>
		<div id="sidebar_contents"><div class="md"><h2>Rules</h2><ol><li><p>Be civil</p></li><li><p>No spam</p></li></ol></div></div>
	</details>
</aside>
</main>
<footer><div class="footer-buttons"><p><span id="version">v0.36.0</span></p></div></footer>
</body>
</html>
""".trimStart()

    val post = $$"""
<!DOCTYPE html>
<html lang="en" class="">
<head><title>Weekly Questions Thread - r/Android</title></head>
<body class="card">
<main>
<div id="column_one">
<!-- POST CONTENT -->
<div class="post highlighted">
	<p class="post_header">
		<a class="post_subreddit" href="/r/Android">r/Android</a>
		<span class="dot">&bull;</span>
		<a class="post_author " href="/user/asker">u/asker</a>
		<small class="author_flair"><span>Pixel 9</span></small>
		<span class="dot">&bull;</span>
		<span class="created" title="Mon, 30 Nov 2026 10:00:00 GMT">2d ago</span>
	</p>
	<h1 class="post_title">
			<a href="/r/Android/search?q=flair_name%3A%22Question%22&restrict_sr=on"
				class="post_flair"
				style="color:black; background:#ffd635;"><span>Question</span></a>
		Which phone should I buy?
	</h1>

	<!-- POST MEDIA -->
	<!-- post_type: self -->

	<!-- POST BODY -->
	<div class="post_body">
		<div class="md"><p>I need a phone with a <em>great</em> camera and <a href="/r/GooglePixel">r/GooglePixel</a> says Pixel.<br>
Thoughts?</p>
<blockquote><p>Quoted text</p></blockquote>
<ul><li><p>Option one</p></li><li>Option <strong>two</strong></li></ul>
<pre><code>adb devices
  list</code></pre>
<p>Secret: <span class="md-spoiler-text">it is a Pixel</span> <img src="/static/marketplace-assets/emotes/shrug.gif" width="20" height="20" style="vertical-align:middle"></p>
<table><thead><tr><th>Phone</th><th>Price</th></tr></thead><tbody><tr><td>Pixel</td><td>$799</td></tr></tbody></table>
<figure><a href="/preview/pre/inline1.png"><img src="/preview/pre/inline1.png" loading="lazy"></a></figure>
</div>
		
	</div>
	<div class="post_score" title="1520">
    1.5k
    <span class="label"> Upvotes</span></div>
	<div class="post_footer">
		<ul id="post_links">
			<li>
				<a href="/r/Android/comments/1abcde/which_phone_should_i_buy/">
					<span class="desktop_item">perma</span>link
				</a>
			</li>
			<li><a href="https://reddit.com/r/Android/comments/1abcde/which_phone_should_i_buy/" rel="nofollow">reddit</a></li>
		</ul>
		<p>97%<span id="upvoted"> Upvoted</span></p>
	</div>
</div>

       <div id="commentQueryForms">
		<form id="sort">
			<p id="comment_count">42 comments <span id="sorted_by">sorted by </span></p>
			<select name="sort" title="Sort comments by" id="commentSortSelect"> 
				<option value="confidence" >Confidence</option>
				<option value="top" selected>Top</option>
				<option value="new" >New</option>
      </select>
      </form>
      </div>

		<div class="thread">
<div id="c1" class="comment">
	<div class="comment_left">
    <p class="comment_score" title="250">
         250
    </p>
        <div class="line"></div>
	</div>
	<details class="comment_right" open>
		<summary class="comment_data">
				<a class="comment_author  op" href="/user/asker">u/asker</a>
			<a href="/r/Android/comments/1abcde/which_phone_should_i_buy/c1/?context=3#c1" class="created" title="Mon">1d ago</a>
			<span class="edited" title="Tue">edited 20h ago</span>
		</summary>
		<div class="comment_body ">

<div class="md"><p>Top level reply</p></div></div>
		<blockquote class="replies"><div id="c2" class="comment">
	<div class="comment_left">
    <p class="comment_score" title="12">
         12
    </p>
        <div class="line"></div>
	</div>
	<details class="comment_right" open>
		<summary class="comment_data">
				<a class="comment_author moderator " href="/user/modguy">u/modguy</a>
				<small class="author_flair"><span>Mod</span></small>
			<a href="/r/Android/comments/1abcde/which_phone_should_i_buy/c2/?context=3#c2" class="created" title="Mon">20h ago</a>
		</summary>
		<div class="comment_body "><div class="md"><p>Nested reply</p></div></div>
		<blockquote class="replies"><a class="deeper_replies" href="/r/Android/comments/1abcde/which_phone_should_i_buy/c2">&rarr; More replies (7)</a>
		</blockquote>
	</details>
</div><div id="c3" class="comment">
	<div class="comment_left">
    <p class="comment_score" title="-3">
         -3
    </p>
        <div class="line"></div>
	</div>
	<details class="comment_right" >
		<summary class="comment_data">
				<span class="comment_author ">u/[deleted]</span>
			<a href="/r/Android/comments/1abcde/which_phone_should_i_buy/c3/?context=3#c3" class="created" title="Mon">19h ago</a>
		</summary>
		<div class="comment_body "><div class="md"><p>[removed]</p></div></div>
		<blockquote class="replies">
		</blockquote>
	</details>
</div>
		</blockquote>
	</details>
</div>
		</div><div class="thread">
<div id="c4" class="comment">
	<div class="comment_left">
    <p class="comment_score" title="5">
         5
    </p>
        <div class="line"></div>
	</div>
	<details class="comment_right" open>
		<summary class="comment_data">
				<a class="comment_author  " href="/user/someone">u/someone</a>
			<a href="#" class="created" title="Mon">3h ago</a>
		</summary>
		<div class="comment_body_filtered ">(Filtered content)</div>
		<blockquote class="replies">
		</blockquote>
	</details>
</div>
		</div><div class="thread">
<a class="deeper_replies" href="?cursor=YzI%3D">&rarr; More comments (90)</a>
		</div>
	</div>
</main>
</body>
</html>
""".trimStart()

    val postGallery = $$"""
<html><body><main><div id="column_one">
<div class="post highlighted">
	<p class="post_header">
		<a class="post_subreddit" href="/r/EarthPorn">r/EarthPorn</a>
		<a class="post_author " href="/user/hiker">u/hiker</a>
		<span class="created" title="">4h ago</span>
	</p>
	<h1 class="post_title">
		Mountains [OC]
		 <small class="nsfw">NSFW</small>
	</h1>
	<!-- POST MEDIA -->
	<!-- post_type: gallery -->
	<div class="gallery">
	<figure>
			<a href="/preview/pre/g1.jpg" ><img loading="lazy" alt="Gallery image" src="/preview/pre/g1.jpg"/></a>
			<figcaption>
				<p>First peak</p>
				<p><a class="outbound_url" href="https://example.com/print" rel="nofollow">https://example.com/print</a>
			</figcaption>
		</figure><figure>
			<a href="/preview/pre/g2.jpg" ><img loading="lazy" alt="Gallery image" src="/preview/pre/g2.jpg"/></a>
			<figcaption>
				<p></p>
			</figcaption>
		</figure>
	</div>
	<div class="post_body">
		<div class="post_poll">
			<span>120 votes,</span>
			<span title="x">Voting ended 2d ago</span>
			<div class="poll_option"><div class="poll_chart most_voted"></div><span>80</span><span>Yes</span></div>
			<div class="poll_option"><div class="poll_chart" style="width: 50%"></div><span>40</span><span>No</span></div>
		</div>
	</div>
	<div class="post_score" title="7">7<span class="label"> Upvotes</span></div>
	<div class="post_footer">
		<ul id="post_links"><li><a href="/r/EarthPorn/comments/1gal99/mountains_oc/">permalink</a></li></ul>
		<p>100%<span id="upvoted"> Upvoted</span></p>
	</div>
</div>
<div id="commentQueryForms"><form id="sort"><p id="comment_count">0 comments <span id="sorted_by">sorted by </span></p></form></div>
</div></main></body></html>
""".trimStart()

    val user = $$"""
<html><body><main>
    <div id="column_one">
        <form id="sort">
            <div id="listing_options">
                <a class="selected" href="/user/spez/overview">Overview</a>
                <a href="/user/spez/comments">Comments</a>
            </div>
            <select id="sort_select" name="sort">
		<option value="hot" >Hot</option>
		<option value="new" selected>New</option>
            </select>
        </form>
        <div id="posts">
	<div class="post" id="1usr01">
		<p class="post_header">
			<a class="post_subreddit" href="/r/announcements">r/announcements</a>
			<a class="post_author admin" href="/u/spez">u/spez</a>
			<span class="created" title="">1y ago</span>
		</p>
		<h2 class="post_title"><a href="/r/announcements/comments/1usr01/hello/">Hello</a></h2>
		<div class="post_score" title="1">1<span class="label"> Upvotes</span></div>
		<div class="post_body post_preview"><div class="md"><p>Body text</p></div></div>
		<div class="post_footer"><a href="/r/announcements/comments/1usr01/hello/" class="post_comments" title="2 comments">2 comments</a></div>
	</div>
            <div class="comment user-comment">
                <div class="comment_left">
                    <p class="comment_score" title="45">
                         45 
                    </p>
                    <div class="line"></div>
                </div>
                <details class="comment_right" open>
                    <summary class="comment_data">
                        <a
                            class="comment_link"
                            href="/r/pics/comments/1xyz/a_photo/kcom1/#kcom1"
                            title="A photo"
                            >A photo</a
                        >
                        <div class="user_comment_data_divider">
                            <span class="created-in">&nbsp;in&nbsp;</span>
                            <a
                                class="comment_subreddit"
                                href="/r/pics"
                                >r/pics</a
                            >
                            <span class="dot">&bull;</span>
                            <span class="created" title=""
                                >&nbsp;2d ago</span
                            >
                        </div>
                    </summary>
                    <p class="comment_body"><div class="md"><p>Nice <em>shot</em>!</p></div></p>
                </details>
            </div>
        </div>
        <footer>
            <a href="?sort=new&t=&after=t1_kcom1" accesskey="N">NEXT</a>
        </footer>
    </div>
    <aside>
        <div class="panel" id="user">
            <img loading="lazy" id="user_icon" src="/style/avatar.png" alt="User icon" />
            <h1 id="user_title">spez</h1>
            <p id="user_name">u/spez</p>
            <div id="user_description">CEO</div>
            <div id="user_details">
                <label>Karma</label>
                <label>Created</label>
                <div>123,456</div>
                <div>Jun 6, 2005</div>
            </div>
        </div>
    </aside>
</main></body></html>
""".trimStart()

    val search = $$"""
<html><body><main>
	<div id="column_one">
		<form id="search_sort">
			<select id="sort_options" name="sort" title="Sort results by">
				<option value="relevance" selected>Relevance</option>
				<option value="new" >New</option>
			</select>
			<select id="timeframe" name="t"><option value="all" selected>All</option></select>
		</form>
		<div id="search_subreddits">
			<a href="/r/rust" class="search_subreddit">
				<div class="search_subreddit_left"><img loading="lazy" src="/style/rust.png" alt="r/rust icon"></div>
				<div class="search_subreddit_right">
					<p class="search_subreddit_header"> 
						<span class="search_subreddit_name">r/rust</span>
						<span class="dot">&bull;</span>
						<span class="search_subreddit_members" title="300000 Members">300k Members</span>
					</p>
					<p class="search_subreddit_description">A place for all things Rust</p>
				</div>
			</a>
			<a href="?q=rust&sort=&t=&type=sr_user" class="search_subreddit" id="more_subreddits">More subreddit results →</a>
		</div>
					<div class="comment">
						<div class="comment_left">
							<p class="comment_score" title="9">
                            9
                            </p>
							<div class="line"></div>
						</div>
						<details class="comment_right" open>
							<summary class="comment_data">
								<a class="comment_link" href="/r/rust/comments/1q/borrowck/kq1/">COMMENT</a>
								<span class="created" title="">1h ago</span>
							</summary>
							<p class="comment_body">&lt;div class=&quot;md&quot;&gt;&lt;p&gt;Use &lt;code&gt;Rc&lt;/code&gt;&lt;/p&gt;&lt;/div&gt;</p>
						</details>
					</div>
		<footer>
			<a href="?q=rust&restrict_sr=
				&sort=relevance&t=all
				&after=t3_abc9" accesskey="N">NEXT</a>
		</footer>
	</div>
</main></body></html>
""".trimStart()

    val nsfw = $$"""
<html><body><main><div id="nsfw_landing"><h1>&#128561; r/spicy is a NSFW community!</h1><br /><p>Enable "Show NSFW posts" in <a href="/settings">settings</a>.</p></div></main></body></html>
""".trimStart()

    val error = $$"""
<html><body><main><div id="error"><h1>Subreddit doesn't exist</h1><h3><a href="https://www.redditstatus.com/">Reddit Status</a></h3></div></main></body></html>
""".trimStart()
}
