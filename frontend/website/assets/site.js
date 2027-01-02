// Fills contact details from site-config.js and runs the menu, search, focus effect, condition viewer and eye diagram.
// No tracking, no cookies.
(function () {
  var s = window.SITE || {};
  function digits(v) { return String(v || '').replace(/[^0-9+]/g, ''); }
  function tel(v) { var d = digits(v); return d.charAt(0) === '0' ? 'tel:+91' + d.slice(1) : 'tel:' + d; }
  document.querySelectorAll('[data-site]').forEach(function (el) {
    var key = el.getAttribute('data-site');
    var value = s[key];
    var empty = !value || (Array.isArray(value) && value.length === 0);
    var holder = el.closest('[data-site-optional]');
    if (empty) {
      if (holder) { holder.hidden = true; } else { el.hidden = true; }
      return;
    }
    var keepText = el.hasAttribute('data-keep-text');
    if (key === 'phone' || key === 'mobile') {
      if (el.tagName === 'A') { el.href = tel(value); }
      if (!keepText) { el.textContent = value; }
    } else if (key === 'whatsapp') {
      if (el.tagName === 'A') { el.href = 'https://wa.me/' + digits(value).replace('+', ''); el.rel = 'noopener'; }
      if (!keepText) { el.textContent = value; }
    } else if (key === 'email') {
      if (el.tagName === 'A') { el.href = 'mailto:' + value; }
      if (!keepText) { el.textContent = value; }
    } else if (key === 'mapUrl' || key === 'bookingUrl') {
      el.href = value;
      el.rel = 'noopener';
    } else if (Array.isArray(value)) {
      el.textContent = '';
      value.forEach(function (line, i) { if (i) { el.appendChild(document.createElement('br')); } el.appendChild(document.createTextNode(line)); });
    } else {
      el.textContent = value;
    }
  });
  var year = document.getElementById('year');
  if (year) { year.textContent = String(new Date().getFullYear()); }
  var button = document.querySelector('.menu-button');
  var nav = document.getElementById('site-nav');
  if (button && nav) {
    button.addEventListener('click', function () {
      var open = nav.classList.toggle('open');
      button.setAttribute('aria-expanded', open ? 'true' : 'false');
    });
  }
  // Doctors page: show doctors by area of care.
  var filters = document.querySelectorAll('.filter button');
  filters.forEach(function (b) {
    b.addEventListener('click', function () {
      var want = b.getAttribute('data-filter');
      filters.forEach(function (o) { o.setAttribute('aria-pressed', o === b ? 'true' : 'false'); });
      document.querySelectorAll('.doctor').forEach(function (card) {
        var tags = (card.getAttribute('data-tags') || '').split(' ');
        card.hidden = !!want && tags.indexOf(want) === -1;
      });
    });
  });
  // Things come into focus as they enter the screen. Only what starts below the screen is hidden first.
  var root = document.documentElement;
  root.classList.add('js');
  if ('IntersectionObserver' in window) {
    var seen = new IntersectionObserver(function (entries) {
      entries.forEach(function (e) { if (e.isIntersecting) { e.target.classList.add('in'); seen.unobserve(e.target); } });
    }, { rootMargin: '0px 0px -8% 0px' });
    document.querySelectorAll('main .section-head, main .doctor, main .gallery li, main .viewer, main .eye-map, main .branch, main .steps li, main .glance, main .care .intro').forEach(function (el) {
      if (el.getBoundingClientRect().top > window.innerHeight) { el.classList.add('fx'); seen.observe(el); }
    });
  }

  // See what the patient sees: one picture, shown as each condition changes it.
  document.querySelectorAll('[data-viewer]').forEach(function (v) {
    var caption = v.querySelector('figcaption');
    v.querySelectorAll('[data-view]').forEach(function (b) {
      if (b === v) { return; }
      b.addEventListener('click', function () {
        var want = b.getAttribute('data-view');
        v.setAttribute('data-view', want);
        v.querySelectorAll('button[data-view]').forEach(function (o) { o.setAttribute('aria-pressed', o === b ? 'true' : 'false'); });
        v.querySelectorAll('[data-for]').forEach(function (t) {
          t.hidden = t.getAttribute('data-for') !== want;
          if (!t.hidden && caption) { caption.textContent = t.getAttribute('data-caption'); }
        });
      });
    });
  });

  // The eye diagram and its list light each other up.
  document.querySelectorAll('[data-eye-map]').forEach(function (m) {
    function light(part, on) { m.querySelectorAll('[data-part="' + part + '"]').forEach(function (a) { a.classList.toggle('on', on); }); }
    m.querySelectorAll('[data-part]').forEach(function (a) {
      var part = a.getAttribute('data-part');
      ['mouseenter', 'focus'].forEach(function (ev) { a.addEventListener(ev, function () { light(part, true); }); });
      ['mouseleave', 'blur'].forEach(function (ev) { a.addEventListener(ev, function () { light(part, false); }); });
    });
  });

  // Site search: doctors, specialities, conditions and pages, from assets/search-index.js.
  var panel = document.querySelector('[data-search]');
  if (panel) {
    var input = panel.querySelector('input');
    var list = panel.querySelector('ul');
    var none = panel.querySelector('.none');
    var opener = null;
    var show = function (q) {
      var words = q.toLowerCase().split(/\s+/).filter(Boolean);
      var all = window.SEARCH || [];
      var hits = all.filter(function (p) {
        var hay = (p.t + ' ' + p.k + ' ' + p.w).toLowerCase();
        return words.every(function (w) { return hay.indexOf(w) !== -1; });
      });
      if (!words.length) { hits = all.filter(function (p) { return p.k === 'Speciality' || p.k === 'Doctor' || p.k === 'Location'; }); }
      list.textContent = '';
      hits.slice(0, 12).forEach(function (p) {
        var li = document.createElement('li');
        var a = document.createElement('a');
        var b = document.createElement('b');
        var k = document.createElement('span');
        a.href = p.u; b.textContent = p.t; k.textContent = p.k;
        a.appendChild(b); a.appendChild(k); li.appendChild(a); list.appendChild(li);
      });
      none.hidden = hits.length > 0;
    };
    var close = function () { panel.hidden = true; if (opener) { opener.focus(); } };
    document.querySelectorAll('[data-search-open]').forEach(function (b) {
      b.addEventListener('click', function () { opener = b; panel.hidden = false; input.value = ''; show(''); input.focus(); });
    });
    panel.querySelector('[data-search-close]').addEventListener('click', close);
    panel.addEventListener('click', function (e) { if (e.target === panel) { close(); } });
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape' && !panel.hidden) { close(); }
      if (e.key === '/' && panel.hidden && !/input|textarea|select/i.test((e.target.tagName || ''))) { e.preventDefault(); opener = null; panel.hidden = false; show(''); input.focus(); }
    });
    input.addEventListener('input', function () { show(input.value); });
  }
})();
