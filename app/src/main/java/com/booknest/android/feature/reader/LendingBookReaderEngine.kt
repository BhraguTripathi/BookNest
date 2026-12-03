package com.booknest.android.feature.reader

/**
 * Pure JavaScript & CSS injection builders for rendering Internet Archive's official bare
 * BookReader (`<ia-book-theater>` / `<ia-bookreader>` / `<br-mode-1up>`) cleanly inside
 * BookNest's real-book paper viewport without any IA toolbars, floating buttons, scrollbars,
 * peeking adjacent pages, or DRM bypass.
 */
internal object LendingBookReaderEngine {

    /**
     * Builds the JavaScript payload that:
     * 1. Skins Light DOM and nested Shadow DOMs (`ia-book-theater`, `ia-bookreader`) to match
     *    BookNest's paper palette and remove ALL IA chrome (including the floating search 🔍
     *    and ellipses `...` buttons).
     * 2. Preserves `<br-mode-1up>` native scrollability (`overflow: auto` with invisible
     *    scrollbars) so `m1.scrollTop` and `updateVisibleRegion()` genuinely mount and load
     *    any target page while pre-fetching previous/next pages in the background.
     * 3. Fits each page cleanly to 96% of BookNest's paper sheet (`fitScale`), centers it both
     *    horizontally and vertically, and isolates only the active page container.
     * 4. Keeps `window.__booknestTargetPage` authoritative against IA's delayed 1-second
     *    `handleBrPostInit` reset back to page 0.
     */
    fun buildSkinAndSyncScript(
        pageHex: String,
        isDark: Boolean,
        targetPage: Int
    ): String {
        val nightCss = if (isDark) {
            ".BRpagecontainer img, .BRpagecontainer canvas, .BRpageimage { filter: invert(0.88) hue-rotate(180deg) !important; }"
        } else {
            ".BRpagecontainer img, .BRpagecontainer canvas, .BRpageimage { filter: none !important; }"
        }

        return """
            (function() {
                try {
                    window.__booknestTargetPage = $targetPage;
                    window.__booknestPageHex = '$pageHex';

                    var lightCss = `
                        html, body {
                            background: $pageHex !important;
                            margin: 0 !important;
                            padding: 0 !important;
                            border: 0 !important;
                            width: 100vw !important;
                            height: 100vh !important;
                            overflow: hidden !important;
                        }
                        #wrap, #maincontent, #theatre-ia-wrap, #theatre-ia,
                        ia-book-theater, #IABookReaderWrapper, #BookReader, .BRcontainer {
                            background: $pageHex !important;
                            margin: 0 !important;
                            padding: 0 !important;
                            border: 0 !important;
                            top: 0 !important;
                            bottom: 0 !important;
                            left: 0 !important;
                            right: 0 !important;
                            width: 100vw !important;
                            height: 100vh !important;
                            max-width: 100vw !important;
                            max-height: 100vh !important;
                        }
                        br-mode-1up {
                            display: block !important;
                            width: 100vw !important;
                            height: 100vh !important;
                            max-width: 100vw !important;
                            max-height: 100vh !important;
                            overflow-y: auto !important;
                            overflow-x: auto !important;
                            scrollbar-width: none !important;
                            background: $pageHex !important;
                            margin: 0 !important;
                            padding: 0 !important;
                        }
                        br-mode-1up::-webkit-scrollbar,
                        .BRcontainer::-webkit-scrollbar {
                            display: none !important;
                            width: 0 !important;
                            height: 0 !important;
                        }
                        #topnav, .ia-banners, .ia-banner, ia-topnav, .ia-topnav, #navwrap1, #navwrap2,
                        .navbar, .navia-link, .ia-ux-header, ia-book-actions, .ia-book-actions,
                        #theatre-controls, #IABookReaderMessageWrapper, .IABookReaderMessageWrapper,
                        .BookReaderMessage, .lending-bar-wrapper, .BRtoolbar, #BRtoolbar, .BRfooter,
                        .BRnav, .BRnavline, .BRnavCntlBtm, .BRnavpos, .BRnavcntrl, .BRcontrols,
                        .BRactionbar, .BRmobileMenu, .BRmobileDrawer, .BRsidepanel, .BRReadAloudToolbar,
                        .BRToolbarButton, .BRicon, .BRleafEdgeL, .BRleafEdgeR, .BRpagedivider,
                        .BRpagecontainer .bookmark-button, .BRpagecontainer .BRscreen,
                        .BRpageview-controls, .IABookReaderLoader, .BRpageloading::after, .BRsearch,
                        a[href*="archive.org/account"], a[href*="openlibrary.org"] {
                            display: none !important;
                            visibility: hidden !important;
                            opacity: 0 !important;
                            height: 0 !important;
                            width: 0 !important;
                            pointer-events: none !important;
                        }
                        .BRpagecontainer {
                            background: transparent !important;
                            box-shadow: none !important;
                            border: none !important;
                        }
                        $nightCss
                    `;

                    var shadowCss = `
                        :host {
                            background: $pageHex !important;
                            margin: 0 !important;
                            padding: 0 !important;
                        }
                        button, .toggle-menu, .menu-shortcuts, .shortcuts, .menu-wrapper,
                        .menu-container, .side-menu, .menu, nav, header, footer,
                        ia-menu-slider, ia-icon-ellipses, ia-icon-search, ia-book-actions,
                        [role="toolbar"], [role="navigation"], [role="menubar"] {
                            display: none !important;
                            visibility: hidden !important;
                            opacity: 0 !important;
                            width: 0 !important;
                            height: 0 !important;
                            pointer-events: none !important;
                        }
                    `;

                    var applyStyle = function(root, css, id) {
                        if (!root) return;
                        var st = root.getElementById ? root.getElementById(id) : root.querySelector('#' + id);
                        if (!st) {
                            st = document.createElement('style');
                            st.id = id;
                            (root.head || root).appendChild(st);
                        }
                        if (st.textContent !== css) {
                            st.textContent = css;
                        }
                    };

                    window.__booknestHideChrome = function() {
                        applyStyle(document, lightCss, 'booknest-realbook-light');
                        var walk = function(node) {
                            if (!node || !node.querySelectorAll) return;
                            var all = node.querySelectorAll('*');
                            for (var i = 0; i < all.length; i++) {
                                var el = all[i];
                                var tag = el.tagName ? el.tagName.toLowerCase() : '';
                                if (tag === 'ia-bookreader') {
                                    try {
                                        if (el.menuContents && el.menuContents.length) el.menuContents = [];
                                        if (el.menuShortcuts && el.menuShortcuts.length) el.menuShortcuts = [];
                                        if (el.menuOpened) el.menuOpened = false;
                                        if (!el.loaded) el.loaded = true;
                                    } catch (e) {}
                                }
                                if (el.shadowRoot && tag !== 'br-mode-1up') {
                                    applyStyle(el.shadowRoot, shadowCss, 'booknest-realbook-shadow');
                                    walk(el.shadowRoot);
                                }
                            }
                        };
                        walk(document);
                    };

                    var isolateActivePage = function(m1, activeIdx) {
                        var root = m1 || document;
                        var containers = root.querySelectorAll('.BRpagecontainer');
                        if (!containers || containers.length === 0) return false;
                        var foundActive = false;
                        for (var i = 0; i < containers.length; i++) {
                            var c = containers[i];
                            var attrIdx = c.getAttribute('data-index');
                            var isMatch = (attrIdx !== null && String(attrIdx) === String(activeIdx))
                                || c.classList.contains('pagediv' + activeIdx);
                            if (isMatch) {
                                foundActive = true;
                                c.style.setProperty('visibility', 'visible', 'important');
                                c.style.setProperty('opacity', '1', 'important');
                                var img = c.querySelector('img');
                                var canvas = c.querySelector('canvas');
                                if ((img && img.complete && img.naturalWidth > 20) ||
                                    (canvas && canvas.width > 20)) {
                                    if (window.BookNestBridge) window.BookNestBridge.onVisualPageReady();
                                } else if (img && !img.__booknestHooked) {
                                    img.__booknestHooked = true;
                                    img.addEventListener('load', function() {
                                        if (window.BookNestBridge) window.BookNestBridge.onVisualPageReady();
                                    }, { once: true });
                                }
                            } else {
                                c.style.setProperty('visibility', 'hidden', 'important');
                                c.style.setProperty('opacity', '0', 'important');
                            }
                        }
                        return foundActive;
                    };

                    var alignMode1Up = function(m1, page, cw, ch) {
                        var pIdx = page.index;
                        var topIn = (m1.pageTops && m1.pageTops[pIdx] !== undefined) ? m1.pageTops[pIdx] : 0;
                        var pageTopPx = m1.coordSpace.worldUnitsToVisiblePixels(topIn);
                        var visiblePageH = m1.coordSpace.worldUnitsToVisiblePixels(page.heightInches || 9);
                        var desiredScrollTop = Math.max(0, Math.round(pageTopPx - (ch - visiblePageH) / 2));

                        var visiblePageW = m1.coordSpace.worldUnitsToVisiblePixels(page.widthInches || 6);
                        var spacingIn = m1.SPACING_IN || 0;
                        var visWIn = m1.coordSpace.visiblePixelsToWorldUnits(cw);
                        var leftIn = Math.max(spacingIn, (visWIn - (page.widthInches || 6)) / 2);
                        var pageLeftPx = m1.coordSpace.worldUnitsToVisiblePixels(leftIn);
                        var desiredScrollLeft = Math.max(0, Math.round(pageLeftPx - (cw - visiblePageW) / 2));

                        var scrolled = false;
                        if (Math.abs(m1.scrollTop - desiredScrollTop) > 2) {
                            m1.scrollTop = desiredScrollTop;
                            scrolled = true;
                        }
                        if (Math.abs(m1.scrollLeft - desiredScrollLeft) > 2) {
                            m1.scrollLeft = desiredScrollLeft;
                            scrolled = true;
                        }

                        var actualTopOnScreen = pageTopPx - m1.scrollTop;
                        var extraY = Math.max(0, Math.round((ch - visiblePageH) / 2 - actualTopOnScreen));
                        if (m1.${'$'}visibleWorld) {
                            var desiredMargin = extraY + 'px';
                            if (m1.${'$'}visibleWorld.style.marginTop !== desiredMargin) {
                                m1.${'$'}visibleWorld.style.marginTop = desiredMargin;
                            }
                        }
                        return scrolled;
                    };

                    window.__booknestSyncPage = function(idx, forceUpdate) {
                        window.__booknestTargetPage = idx;
                        window.__booknestHideChrome();

                        var brInst = window.br || (window.jQuery && window.jQuery('#BookReader').data('BookReader'));
                        if (!brInst) return;

                        if (brInst.mode !== 1 && brInst.switchMode) {
                            try { brInst.switchMode(1); } catch (e) {}
                            return;
                        }

                        var m1 = (brInst._modes && brInst._modes.mode1Up && brInst._modes.mode1Up.mode1UpLit)
                            || document.querySelector('br-mode-1up');

                        if (!m1 || !m1.pages || m1.pages.length === 0 || !m1.coordSpace) {
                            if (forceUpdate && brInst.jumpToIndex) {
                                try { brInst.jumpToIndex(idx, { smooth: false, ariaLive: false }); } catch (e) {}
                            }
                            return;
                        }

                        var page = null;
                        for (var i = 0; i < m1.pages.length; i++) {
                            if (m1.pages[i].index === idx) { page = m1.pages[i]; break; }
                        }
                        if (!page) {
                            for (var j = m1.pages.length - 1; j >= 0; j--) {
                                if (m1.pages[j].index <= idx) { page = m1.pages[j]; break; }
                            }
                            if (!page) page = m1.pages[0];
                        }
                        var pIdx = page.index;

                        var cw = m1.clientWidth || window.innerWidth || document.documentElement.clientWidth;
                        var ch = m1.clientHeight || window.innerHeight || document.documentElement.clientHeight;
                        if (cw < 40 || ch < 40) return;

                        if (m1.htmlDimensionsCacher && m1.htmlDimensionsCacher.updateClientSizes) {
                            if (m1.htmlDimensionsCacher.clientWidth !== cw || m1.htmlDimensionsCacher.clientHeight !== ch) {
                                m1.htmlDimensionsCacher.updateClientSizes();
                            }
                        }

                        var renderedW = m1.coordSpace.worldUnitsToRenderedPixels(page.widthInches || 6);
                        var renderedH = m1.coordSpace.worldUnitsToRenderedPixels(page.heightInches || 9);
                        var fitScale = Math.min((cw * 0.96) / renderedW, (ch * 0.96) / renderedH);
                        fitScale = Math.max(0.1, Math.min(3.0, fitScale));

                        var scaleChanged = Math.abs((m1.scale || 1) - fitScale) > 0.006;
                        if (scaleChanged) {
                            m1.scale = fitScale;
                            if (m1.${'$'}visibleWorld) m1.${'$'}visibleWorld.style.transform = 'scale(' + fitScale + ')';
                            if (m1.${'$'}world) m1.${'$'}world.style.transform = 'scale(' + fitScale + ')';
                        }

                        var scrolled = alignMode1Up(m1, page, cw, ch);
                        var hasActiveDom = isolateActivePage(m1, pIdx);

                        if (forceUpdate || scaleChanged || scrolled || !hasActiveDom) {
                            if (m1.updateVisibleRegion) m1.updateVisibleRegion();
                            if (m1.computeVisiblePages) m1.visiblePages = m1.computeVisiblePages();
                            if (m1.computeRenderedPages) m1.renderedPages = m1.computeRenderedPages();
                            if (m1.requestUpdate) m1.requestUpdate();

                            if (m1.updateComplete && m1.updateComplete.then) {
                                m1.updateComplete.then(function() {
                                    if (window.__booknestTargetPage !== idx) return;
                                    alignMode1Up(m1, page, cw, ch);
                                    if (m1.updateVisibleRegion) m1.updateVisibleRegion();
                                    if (m1.computeVisiblePages) m1.visiblePages = m1.computeVisiblePages();
                                    if (m1.computeRenderedPages) m1.renderedPages = m1.computeRenderedPages();
                                    isolateActivePage(m1, pIdx);
                                });
                            }
                        }
                    };

                    if (!window.__booknestPollStarted) {
                        window.__booknestPollStarted = true;
                        setInterval(function() {
                            if (window.__booknestTargetPage !== undefined) {
                                window.__booknestSyncPage(window.__booknestTargetPage, false);
                            }
                        }, 220);
                    }

                    window.__booknestSyncPage($targetPage, true);
                } catch (e) {}
            })();
        """.trimIndent()
    }

    /**
     * Lightweight jump script called on every page turn, swipe, edge tap, or bottom scrubber jump.
     */
    fun buildJumpToPageScript(targetPage: Int): String = """
        (function() {
            try {
                window.__booknestTargetPage = $targetPage;
                if (window.__booknestSyncPage) {
                    window.__booknestSyncPage($targetPage, true);
                } else {
                    window.location.hash = '#page/n$targetPage/mode/1up';
                }
            } catch (e) {}
        })();
    """.trimIndent()
}
