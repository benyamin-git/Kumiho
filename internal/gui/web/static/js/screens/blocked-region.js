import { t, tp, formatNumber } from "../i18n.js";

/* The Blocked region guide (v0.11.0): the reusable first-run screen that
 * explains the ways through an HTTP 451 region. It is not a wizard step: the
 * onboarding consent preflight, Settings → Region and the dashboard error
 * notice all navigate here, and the numbered wizard count stays four.
 *
 * Option 1 (Prepare now) leads because the engine can often reach Mozilla
 * through a reachable sibling host and Guardian's doubled path without any
 * outside help. Option 2 (another VPN) and Option 3 (the user's relay) are the
 * fallbacks; the relay keeps its honest boundary: it does not proxy the
 * browser sign-in page.
 * The prepared card counts down the ten-minute pass from status.pass_expires
 * (an epoch, added for this screen) so the handoff survives a restart.
 */

let cleanup = null;

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function shortClock(seconds) {
  const total = Math.max(0, Math.floor(seconds));
  const m = Math.floor(total / 60);
  const s = total % 60;
  return formatNumber(m) + ":" + formatNumber(s, { minimumIntegerDigits: 2 });
}

function relayText(result) {
  if (!result) return "";
  if (result.ok) {
    if (typeof result.latency_ms === "number") {
      return t("region.relay.latency", { latency: formatNumber(Math.round(result.latency_ms)) });
    }
    return t("region.relay.ok");
  }
  if (result.status === 401 || result.status === 403) return t("region.relay.rejected");
  return t("region.relay.unreachable");
}

/** One fallback path as a native disclosure card, with an optional chip. */
function pathCard(title, open, meta) {
  const details = document.createElement("details");
  details.className = "card region__path";
  details.open = !!open;
  const summary = el("summary", "region__path-summary");
  summary.append(el("span", "region__path-title", title));
  if (meta) summary.append(el("span", "chip region__path-meta", meta));
  const body = el("div", "region__path-body");
  details.append(summary, body);
  return { details: details, summary: summary, body: body };
}

function build(host) {
  const root = el("div", "region");

  // ---------------------------------------------------------- the hero
  // Option 1 leads: a dynamic prepared-pass surface with one clear primary
  // action, the secondary handoff action, and the preserved guidance inside a
  // collapsed disclosure.
  const handoff = el("section", "card card--raised region__handoff region__hero");
  const eyebrow = el("p", "region__eyebrow", t("region.hero.eyebrow"));
  const handoffTitle = el("h2", "card__title", t("region.hero.no_pass_title"));
  const handoffBody = el("p", "region__summary region__handoff-body");
  const handoffActions = el("div", "region__actions");
  const prepare = el("button", "button button--filled", t("region.handoff.prepare"));
  prepare.type = "button";
  const connect = el("button", "button button--filled", t("region.handoff.connect"));
  connect.type = "button";
  const signIn = el("button", "button button--filled", t("region.check.sign_in"));
  signIn.type = "button";
  const dashboard = el("button", "button button--text", t("region.handoff.dashboard"));
  dashboard.type = "button";
  handoffActions.append(connect, prepare, signIn, dashboard);
  const how = document.createElement("details");
  how.className = "region__how";
  how.append(el("summary", "region__how-summary", t("region.hero.how")));
  const howBody = el("div", "region__how-body");
  const oneList = el("ol", "region__steps");
  for (const text of [
    t("region.option1.step1"),
    t("region.option1.step2"),
    t("region.option1.step3"),
    t("region.option1.step4"),
  ]) oneList.append(el("li", null, text));
  howBody.append(oneList, el("p", "field__hint", t("region.option1.hint")));
  how.append(howBody);
  handoff.append(eyebrow, handoffTitle, handoffBody, handoffActions, how);

  // ------------------------------------------------------------ the check
  const check = el("section", "card region__check");
  const checkTitle = el("h2", "card__title", t("region.check.title"));
  const checkChip = el("span", "chip region__check-chip");
  const checkCaveat = el("p", "region__caveat", t("region.network.browser_caveat"));
  checkCaveat.hidden = true;
  const hosts = el("ul", "region__hosts");
  const checkActions = el("div", "region__actions");
  const recheck = el("button", "button button--tonal", t("region.check.recheck"));
  recheck.type = "button";
  checkActions.append(recheck);
  check.append(checkTitle, checkChip, checkCaveat, hosts, checkActions);

  // ------------------------------------------------------ fallback routes
  const fallbacks = el("section", "region__fallbacks");
  fallbacks.append(el("h2", "card__title", t("region.fallback.title")));
  const two = pathCard(
    t("region.option2.title"),
    true,
    t("region.fallback.option2_meta"),
  );
  const twoList = el("ol", "region__steps");
  for (const text of [
    t("region.option2.step1"),
    t("region.option2.step2"),
    t("region.option2.step3"),
    t("region.option2.step4"),
    t("region.option2.step5"),
  ]) twoList.append(el("li", null, text));
  two.body.append(twoList, el("p", "field__hint", t("region.option2.hint")));
  fallbacks.append(two.details);

  const three = pathCard(
    t("region.option3.title"),
    false,
    t("region.fallback.option3_meta"),
  );
  const threeIntro = el("p", "region__summary", t("region.option3.intro"));
  const relayField = el("div", "field region__field");
  const relayLabel = el("label", "field__label", t("region.relay_url"));
  relayLabel.htmlFor = "region-relay-url";
  const relayInput = document.createElement("input");
  relayInput.className = "input";
  relayInput.id = "region-relay-url";
  relayInput.type = "url";
  relayInput.autocomplete = "off";
  relayInput.spellcheck = false;
  relayInput.dir = "ltr";
  relayInput.placeholder = t("region.relay_url_placeholder");
  const relayApply = el("button", "button button--tonal", t("region.relay.apply"));
  relayApply.type = "button";
  const relayRow = el("div", "region__inline");
  relayRow.append(relayInput, relayApply);
  relayField.append(relayLabel, relayRow);

  const tokenField = el("div", "field region__field");
  const tokenLabel = el("label", "field__label", t("region.relay_token"));
  tokenLabel.htmlFor = "region-relay-token";
  const tokenInput = document.createElement("input");
  tokenInput.className = "input";
  tokenInput.id = "region-relay-token";
  tokenInput.type = "password";
  tokenInput.autocomplete = "new-password";
  tokenInput.spellcheck = false;
  tokenInput.dir = "auto";
  tokenInput.placeholder = t("region.relay_token_placeholder");
  const tokenSave = el("button", "button button--tonal", t("region.relay.save_token"));
  tokenSave.type = "button";
  const tokenRow = el("div", "region__inline");
  tokenRow.append(tokenInput, tokenSave);
  tokenField.append(tokenLabel, tokenRow);

  const testRow = el("div", "region__inline");
  const test = el("button", "button button--tonal", t("region.relay.test"));
  test.type = "button";
  const testResult = el("span", "region__relay-result");
  testResult.setAttribute("aria-live", "polite");
  testRow.append(test, testResult);

  const threeList = el("ol", "region__steps");
  for (const text of [
    t("region.option3.step1"),
    t("region.option3.step2"),
    t("region.option3.step3"),
  ]) threeList.append(el("li", null, text));
  three.body.append(
    threeIntro,
    threeList,
    relayField,
    tokenField,
    testRow,
    el("p", "field__hint", t("region.option3.hint")),
    el("p", "field__hint", t("region.browser_note")),
  );
  fallbacks.append(three.details);

  const status = el("p", "region__status");
  status.setAttribute("aria-live", "polite");
  status.hidden = true;
  const details = el("p", "region__details");
  details.dir = "ltr";
  details.hidden = true;
  const relayDetails = el("p", "region__details region__relay-details");
  relayDetails.dir = "ltr";
  relayDetails.hidden = true;
  testRow.append(relayDetails);

  const footer = el("p", "region__footer", t("region.footer.pass_note"));
  root.append(handoff, check, fallbacks, footer, status, details);
  host.append(root);

  return {
    checkChip: checkChip, checkCaveat: checkCaveat, hosts: hosts, recheck: recheck, signIn: signIn,
    handoff: handoff, handoffTitle: handoffTitle, handoffBody: handoffBody,
    prepare: prepare, connect: connect, dashboard: dashboard,
    relayInput: relayInput, relayApply: relayApply, tokenInput: tokenInput, tokenSave: tokenSave,
    test: test, testResult: testResult, relayDetails: relayDetails,
    status: status, details: details,
  };
}

export default {
  mount(host, ctx) {
    const ui = build(host);
    const view = { urlTouched: false, tokenTouched: false, busy: false, second: 0 };
    let timer = 0;

    function snapshot() {
      const state = ctx.store.get();
      return state && typeof state === "object" ? state : {};
    }

    function send(action, payload) {
      return ctx.send(action, payload).then(function (err) {
        if (err) {
          ui.status.textContent = t("region.error.daemon");
          ui.status.dataset.tone = "bad";
          ui.status.hidden = false;
          ui.details.textContent = err;
          ui.details.hidden = false;
        } else {
          ui.status.hidden = true;
          ui.details.hidden = true;
          delete ui.status.dataset.tone;
        }
        return err;
      });
    }

    function renderCheck(state) {
      const check = state.region_check;
      if (!check) {
        ui.checkChip.textContent = t("region.check.checking");
        delete ui.checkChip.dataset.tone;
        ui.checkCaveat.hidden = true;
        ui.hosts.replaceChildren();
        return;
      }
      const blocked = check.blocked || [];
      if (blocked.length === 0) {
        ui.checkChip.textContent = t("region.network.summary_clear");
        ui.checkChip.dataset.tone = "good";
      } else {
        ui.checkChip.textContent = tp("region.network.summary_blocked", blocked.length, {
          count: formatNumber(blocked.length),
        });
        ui.checkChip.dataset.tone = "bad";
      }
      const fragment = document.createDocumentFragment();
      for (const h of check.hosts || []) {
        const item = el("li", "region__host");
        item.append(el("span", "region__hostname text-ltr", h.host));
        const hostChips = el("span", "region__host-chips");
        const chip = el("span", "chip", t(("region.host.") + (h.status || "unknown")));
        chip.dataset.tone = h.status === "blocked" ? "bad" : h.status === "unknown" ? "warn" : "good";
        hostChips.append(chip);
        if (h.host === "accounts.firefox.com" && h.status === "blocked") {
          hostChips.append(el("span", "chip", t("region.host.browser")));
        }
        item.append(hostChips);
        fragment.append(item);
      }
      ui.hosts.replaceChildren(fragment);
      ui.checkCaveat.hidden = !check.browser_blocked;
    }

    function setVariant(button, variant) {
      button.classList.remove("button--filled", "button--tonal", "button--text");
      button.classList.add(variant);
    }

    function renderHandoff(state) {
      const status = state.status || {};
      const prepared = state.prepare;
      const expires = status.pass_expires;
      const now = Date.now() / 1000;
      const connected = status.connected || status.proxy_only || status.state === "PROXY_ONLY";
      const authed = !!status.authenticated;
      const ready = !!(expires && expires > now);
      const expired = !ready && !!(prepared || (expires && expires <= now));
      ui.signIn.hidden = authed;
      ui.prepare.hidden = !authed;
      ui.connect.hidden = !ready || connected;
      ui.dashboard.hidden = false;
      ui.prepare.disabled = view.busy;
      setVariant(ui.dashboard, "button--text");
      setVariant(ui.connect, "button--filled");
      setVariant(ui.signIn, "button--filled");
      delete ui.handoffBody.dataset.tone;

      if (!authed) {
        ui.handoff.dataset.state = "signed-out";
        ui.handoffTitle.textContent = t("region.hero.signed_out_title");
        ui.handoffBody.textContent = t("region.hero.signed_out_body");
        setVariant(ui.prepare, "button--filled");
      } else if (view.busy) {
        ui.handoff.dataset.state = "preparing";
        ui.handoffTitle.textContent = t("region.hero.no_pass_title");
        ui.handoffBody.textContent = t("region.handoff.preparing");
        setVariant(ui.prepare, "button--filled");
      } else if (ready) {
        ui.handoff.dataset.state = "ready";
        ui.handoffTitle.textContent = t("region.hero.ready_title");
        ui.handoffBody.textContent = t("region.hero.ready_body", {
          time: shortClock(expires - now),
        });
        ui.handoffBody.dataset.tone = expires - now < 60 ? "warn" : "good";
        setVariant(ui.prepare, "button--tonal");
      } else if (expired) {
        ui.handoff.dataset.state = "expired";
        ui.handoffTitle.textContent = t("region.hero.expired_title");
        ui.handoffBody.textContent = t("region.handoff.expired");
        ui.handoffBody.dataset.tone = "warn";
        setVariant(ui.prepare, "button--filled");
      } else {
        ui.handoff.dataset.state = "no-pass";
        ui.handoffTitle.textContent = t("region.hero.no_pass_title");
        ui.handoffBody.textContent = t("region.hero.no_pass_body");
        setVariant(ui.prepare, "button--filled");
      }
      ui.prepare.textContent = view.busy
        ? t("region.handoff.preparing")
        : (ready || expired ? t("region.handoff.prepare_again") : t("region.handoff.prepare"));
    }

    function renderRelay(state) {
      const settings = state.settings;
      if (settings && !view.urlTouched) ui.relayInput.value = settings.relay_url || "";
      ui.tokenInput.placeholder = settings && settings.relay_token_set
        ? t("region.relay_token_saved")
        : t("region.relay_token_placeholder");
      const result = state.relay_test;
      if (result) {
        ui.testResult.textContent = relayText(result);
        ui.testResult.dataset.tone = result.ok ? "good" : "bad";
        const raw = !result.ok && (result.error || (result.status ? "HTTP " + result.status : ""));
        ui.relayDetails.textContent = raw || "";
        ui.relayDetails.hidden = !raw;
      } else {
        ui.testResult.textContent = "";
        delete ui.testResult.dataset.tone;
        ui.relayDetails.textContent = "";
        ui.relayDetails.hidden = true;
      }
    }

    function render() {
      const state = snapshot();
      renderCheck(state);
      renderHandoff(state);
      renderRelay(state);
    }

    ui.recheck.addEventListener("click", function () {
      ui.checkChip.textContent = t("region.check.rechecking");
      delete ui.checkChip.dataset.tone;
      send("region_check", {});
    });
    ui.signIn.addEventListener("click", function () {
      ctx.navigate("onboarding", "login");
    });
    ui.prepare.addEventListener("click", function () {
      if (view.busy) return;
      view.busy = true;
      render();
      send("prepare", {}).then(function () {
        view.busy = false;
        render();
      });
    });
    ui.connect.addEventListener("click", function () {
      send("connect", {}).then(function (err) {
        if (!err) ctx.navigate("dashboard");
      });
    });
    ui.dashboard.addEventListener("click", function () {
      ctx.navigate("dashboard");
    });
    ui.relayApply.addEventListener("click", function () {
      send("settings_set", { key: "relay_url", value: ui.relayInput.value.trim() });
    });
    ui.tokenSave.addEventListener("click", function () {
      if (!ui.tokenInput.value) return;
      send("settings_set", { key: "relay_token", value: ui.tokenInput.value }).then(function (err) {
        if (err) return;
        ui.tokenInput.value = "";
        view.tokenTouched = false;
      });
    });
    ui.relayInput.addEventListener("input", function () { view.urlTouched = true; });
    ui.tokenInput.addEventListener("input", function () { view.tokenTouched = true; });
    ui.test.addEventListener("click", function () {
      ui.testResult.textContent = t("region.testing");
      send("relay_test", {});
    });

    const unsubscribe = ctx.store.subscribe(render);
    timer = window.setInterval(function () {
      view.second++;
      renderHandoff(snapshot());
    }, 1000);

    const state = snapshot();
    if (!state.region_check) send("region_check", {});
    if (!state.settings) send("settings_get", {});
    render();

    cleanup = function () {
      unsubscribe();
      window.clearInterval(timer);
    };
  },

  unmount() {
    if (cleanup) cleanup();
    cleanup = null;
  },
};
