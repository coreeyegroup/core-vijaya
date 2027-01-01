# Generates the Vijaya Eye Clinic landing page (website/index.html).
# Called from build_website.py, which passes its DOCTORS, SPECIALITIES and FAQ lists, so the
# landing page and the inner pages always agree. Do not edit index.html by hand.
# Contact details come from website/assets/site-config.js through data-site attributes.
# The page's styles, script and pictures are in website/landing/.
# The first screen (.s-wrap, id="fx-stage") is reserved for a visual effect to be added later.
import os
from html import escape

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'website')

def pin(src, big=False, focal='50% 50%'): return '<span data-pin="%s" data-src="%s" data-focal="%s"></span>' % ('big' if big else 'small', src, focal)
def lp(src, alt='', focal='50% 50%'): return '<picture class="photo-pic"><img class="photo" src="%s" alt="%s" loading="lazy" decoding="async"></picture>' % (src, alt)
SIZE='<div class="mode-toggle text-size" role="group" aria-label="Text size"><button type="button" data-text-size="1" aria-pressed="true" aria-label="Standard text" title="Standard text">A</button><button type="button" data-text-size="1.15" aria-pressed="false" aria-label="Large text" title="Large text">A</button><button type="button" data-text-size="1.3" aria-pressed="false" aria-label="Largest text" title="Largest text">A</button></div>'
MODE='<div class="mode-toggle" role="group" aria-label="Colour mode"><button type="button" data-mode-toggle="light" aria-pressed="true" aria-label="Light mode" title="Light mode"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6 7 7M17 17l1.4 1.4M5.6 18.4 7 17M17 7l1.4-1.4M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8z"/></svg></button><button type="button" data-mode-toggle="dark" aria-pressed="false" aria-label="Dark mode" title="Dark mode"><svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M20 14.5A8 8 0 1 1 9.500 4a6.500 6.500 0 0 0 10.500 10.500z"/></svg></button></div>'
browse=[('./about','About'),('./specialities','Specialities'),('./doctors','Doctors'),('./patients','Patients and visitors'),('./contact','Contact')]
mp='<svg class="eye-cut" viewBox="-120 0 1480 820" role="img" aria-label="A side-on cutaway of the eye. Light enters through the cornea on the left, passes the iris and lens, crosses the vitreous and lands on the macula at the back.">\n<circle cx="660" cy="410" r="290" fill="#132a4e" stroke="#e9e4d6" stroke-width="12"/>\n<path d="M452 208 Q300 410 452 612" fill="#1b3a68" stroke="#9fd6ff" stroke-width="9" stroke-linecap="round"/>\n<path d="M440 236 Q406 410 440 584 Q520 410 440 236Z" fill="#132a4e" stroke="none"/>\n<path d="M789 168 A274 274 0 0 1 789 652" fill="none" stroke="#ff9a62" stroke-width="10" stroke-linecap="round"/>\n<path d="M452 232 L466 348" stroke="#3fa0a8" stroke-width="20" stroke-linecap="round"/><path d="M466 472 L452 588" stroke="#3fa0a8" stroke-width="20" stroke-linecap="round"/>\n<ellipse cx="506" cy="410" rx="44" ry="96" fill="rgb(240 205 131 / 0.28)" stroke="#f0cd83" stroke-width="5"/>\n<path d="M926 468 L1090 548" stroke="#f0cd83" stroke-width="40" stroke-linecap="round"/><path d="M926 468 L1090 548" stroke="#0e2140" stroke-width="3" stroke-dasharray="10 12"/>\n<circle cx="934" cy="410" r="11" fill="#f0cd83"/>\n<path d="M520 132 Q660 84 800 132" fill="none" stroke="#c9706c" stroke-width="18" stroke-linecap="round"/><path d="M520 688 Q660 736 800 688" fill="none" stroke="#c9706c" stroke-width="18" stroke-linecap="round"/>\n<path d="M392 250 Q330 300 318 372" fill="none" stroke="#e7b7a6" stroke-width="12" stroke-linecap="round"/>\n<path class="ray" d="M60 330 L372 344 L470 372 L548 392 L934 410"/><path class="ray" d="M60 410 L934 410"/><path class="ray" d="M60 490 L372 476 L470 448 L548 428 L934 410"/>\n<g data-place="Cornea"><path class="lead" d="M378 470 L250 640"/><circle cx="378" cy="470" r="6" fill="#f0cd83"/><text x="240" y="648" text-anchor="end">Cornea</text><text class="sub" x="240" y="676" text-anchor="end">Cornea clinic</text></g><g data-place="Eyelids"><path class="lead" d="M340 292 L250 180"/><circle cx="340" cy="292" r="6" fill="#f0cd83"/><text x="240" y="188" text-anchor="end">Eyelids</text><text class="sub" x="240" y="216" text-anchor="end">Oculoplasty clinic</text></g><g data-place="Conjunctiva"><path class="lead" d="M470 196 L400 80"/><circle cx="470" cy="196" r="6" fill="#f0cd83"/><text x="390" y="88" text-anchor="end">Conjunctiva</text><text class="sub" x="390" y="116" text-anchor="end">Dry eye clinic</text></g><g data-place="Iris"><path class="lead" d="M462 300 L560 60"/><circle cx="462" cy="300" r="6" fill="#f0cd83"/><text x="570" y="68" text-anchor="start">Iris</text><text class="sub" x="570" y="96" text-anchor="start">Uvea clinic</text></g><g data-place="Pupil and lens"><path class="lead" d="M506 470 L430 760"/><circle cx="506" cy="470" r="6" fill="#f0cd83"/><text x="420" y="768" text-anchor="end">Pupil and lens</text><text class="sub" x="420" y="796" text-anchor="end">Cataract clinic</text></g><g data-place="White of the eye"><path class="lead" d="M760 138 L800 60"/><circle cx="760" cy="138" r="6" fill="#f0cd83"/><text x="810" y="68" text-anchor="start">White of the eye</text><text class="sub" x="810" y="96" text-anchor="start">General eye check</text></g><g data-place="Vitreous"><path class="lead" d="M700 330 L700 250"/><circle cx="700" cy="330" r="6" fill="#f0cd83"/><text x="710" y="258" text-anchor="start">Vitreous</text><text class="sub" x="710" y="286" text-anchor="start">Vitreo-retinal surgery</text></g><g data-place="Retina"><path class="lead" d="M870 222 L1000 150"/><circle cx="870" cy="222" r="6" fill="#f0cd83"/><text x="1010" y="158" text-anchor="start">Retina</text><text class="sub" x="1010" y="186" text-anchor="start">Retina clinic</text></g><g data-place="Macula"><path class="lead" d="M934 410 L1010 330"/><circle cx="934" cy="410" r="6" fill="#f0cd83"/><text x="1020" y="338" text-anchor="start">Macula</text><text class="sub" x="1020" y="366" text-anchor="start">Diabetic eye clinic</text></g><g data-place="Optic nerve"><path class="lead" d="M1040 524 L960 700"/><circle cx="1040" cy="524" r="6" fill="#f0cd83"/><text x="970" y="708" text-anchor="start">Optic nerve</text><text class="sub" x="970" y="736" text-anchor="start">Neuro-ophthalmology clinic</text></g>\n</svg>'
def grp(title,sub,items,more):
    return '<div><h3>%s <small>%s</small></h3><ul>%s</ul><a class="e-more" href="#talk">%s</a></div>' % (title,sub,''.join('<li><a href="#talk" data-place="%s"><b>%s</b><span class="country">%s</span></a></li>' % (n,n,c) for n,c in items),more)
lists=grp('Front of the eye','Outside in',[('Pupil and lens','Cataract clinic'),('Cornea','Cornea clinic'),('Iris','Uvea clinic'),('White of the eye','General eye check'),('Eyelids','Oculoplasty clinic'),('Conjunctiva','Dry eye clinic')],'All front-of-eye clinics')+grp('Back of the eye','Behind the pupil',[('Retina','Retina clinic'),('Macula','Diabetic eye and macula clinic'),('Optic nerve','Neuro-ophthalmology clinic'),('Vitreous','Vitreo-retinal surgery')],'All back-of-eye clinics')
unders=[('The price shown is the price you pay.','Every charge is listed before you pay, line by line.'),('You know who treats you.','The doctor is named on the clinic page and on your appointment.'),('Everything in writing, before treatment.','Your diagnosis, the options and what each one involves.'),('Costs and cover shown up front.','What you pay and what insurance pays, before you decide.')]
ul=''.join('<li><i>%s</i><div><b>%s</b>%s</div></li>' % (r,t,x) for r,(t,x) in zip(['i.','ii.','iii.','iv.','v.'],unders))
html='''<!DOCTYPE html>
<html lang="en-IN" data-theme="light" data-mode="light" data-look="trust" data-skin="earth">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Vijaya Eye Clinic | Super-speciality eye hospital in Vijayanagar, Bengaluru</title>
<meta name="description" content="Vijaya Eye Clinic, Bengaluru: eye checks, specialist clinics and eye surgery under one roof, with named doctors and one full price in writing.">
<link rel="icon" href="assets/mark.svg" type="image/svg+xml">
<link rel="stylesheet" href="landing/site.css">
</head>
<body data-fx-speed="normal">
<a class="skip" href="#content">Skip to content</a>
<header class="site-header">
<nav aria-label="Main" class="mainbar wrap">
<a href="./" class="brand" aria-label="Vijaya Eye Clinic home"><img class="logo" src="assets/logo-mark.png" alt="" width="40" height="40"><span class="wordmark">Vijaya Eye Clinic</span></a>
<ul class="browse">BROWSE</ul>
<span class="spacer"></span>
<ul aria-label="Appointments and staff"><li><a href="./contact" data-site="bookingUrl">Book appointment</a></li><li><a href="./staff/" class="strong">Staff login</a></li></ul>
<a href="./specialities" class="icon-link search-link" aria-label="Browse specialities"><svg aria-hidden="true" width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><circle cx="11" cy="11" r="7"/><path d="m20 20-4-4"/></svg></a>
<a href="#come" class="pill-link emergency">Emergency</a>
<a href="#talk" class="pill-link talk">Talk to us</a>
<span class="wide-only header-mode">SIZE</span>
<details class="menu"><summary aria-label="Menu"><svg aria-hidden="true" width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M4 7h16M4 12h16M4 17h16"/></svg></summary>
<div class="menu-sheet"><ul>MENUBIG<li><a href="#come">Eye emergency</a></li><li><a href="./contact" data-site="bookingUrl">Book appointment</a></li><li class="menu-account"><a href="./staff/">Staff login</a></li><li class="menu-mode"><span>Text size</span>SIZE</li><li class="menu-mode"><span>Appearance</span>MODE</li></ul>
<p class="menu-reach"><a href="./contact" class="button" data-site="whatsapp" data-keep-text>WhatsApp us</a><a href="./contact" class="button quiet" data-site="phone" data-keep-text>Call the clinic</a></p></div></details>
</nav>
</header>
<div id="content">
<main class="earth">
<svg id="pin-defs" class="e-defs" width="0" height="0" aria-hidden="true" focusable="false"></svg>

<div class="t-run"><section class="e-hero v-hero t-hero s-hero ready live clear done seen" aria-labelledby="hero-title" data-under-header="top">
<div class="e-words">
<p class="s-eyebrow">Super speciality eye hospital · Bengaluru · Since 1985</p>
<h1 id="hero-title">Complete eye care, <em>clearly explained.</em></h1>
<p class="s-lead">Eye checks, specialist clinics and surgery under one roof. Your doctor, your options and the full price are set out in writing before you decide.</p>
<p class="v-acts"><a class="e-btn gold" href="./contact" data-site="bookingUrl">Book an eye check</a><a class="e-btn line" href="./specialities">Find a specialist</a></p>
</div>
<div class="e-stage v-stage">
<div class="o-wrap s-wrap" id="fx-stage" data-fx="off"><img class="s-photo" src="landing/earth/hero.webp" srcset="landing/earth/hero-1064.webp 1064w, landing/earth/hero.webp 1774w" sizes="(max-width: 819px) 160vw, 100vw" alt="A close view of a woman's face in warm light with a blue edge light, her eyes looking to one side" width="1774" height="887" fetchpriority="high" decoding="async"></div>
</div>
<div class="finder">
<div class="finder-tabs" role="tablist" aria-label="What care do you need?">
<button type="button" role="tab" id="tab-group" aria-controls="panel-group" aria-selected="true">Eye check<small>Routine, glasses</small></button>
<button type="button" role="tab" id="tab-custom" aria-controls="panel-custom" aria-selected="false">Specialist care<small>Cataract, retina, more</small></button>
<button type="button" role="tab" id="tab-privilege" aria-controls="panel-privilege" aria-selected="false">Surgery<small>Planned, explained</small></button>
</div>
<div class="finder-panel" role="tabpanel" id="panel-group" aria-labelledby="tab-group">
<p>Book online or call us. Walk-ins are welcome during clinic hours.</p>
<div class="finder-links"><a class="btn solid" href="./contact" data-site="bookingUrl">Book appointment</a><a class="btn" href="./patients">Plan your visit</a><a class="btn" href="./contact">Find us</a></div>
</div>
<div class="finder-panel" role="tabpanel" id="panel-custom" aria-labelledby="tab-custom" hidden>
<p>A clinic for each part of the eye, with the specialist named. You get a written plan and one full price before you decide.</p>
<div class="finder-links"><a class="btn solid" href="./doctors">Meet the doctors</a><a class="btn" href="./specialities">Cataract</a><a class="btn" href="./specialities">Retina</a><a class="btn" href="./specialities">Glaucoma</a><a class="btn" href="./specialities">Children</a></div>
</div>
<div class="finder-panel" role="tabpanel" id="panel-privilege" aria-labelledby="tab-privilege" hidden>
<p>Cataract, laser and retinal surgery, planned with you. Every option and price in writing before you decide.</p>
<div class="finder-links"><a class="btn solid" href="./specialities">About our surgery</a><a class="btn" href="./patients">Insurance and cashless</a></div>
</div>
</div>
</section></div>

<section class="e-assure" aria-label="Vijaya Eye Clinic at a glance"><ul class="e-w">
<li><b>Since 1985</b>Founded by Dr. Vasant N Patil.</li>
<li><b>1,00,000+ surgeries</b>Performed at the clinic.</li>
<li><b>Two branches</b>Vijayanagar and Nagadevanahalli.</li>
<li><b>ISO 9001:2015</b>Certified quality management.</li>
</ul></section>

<section class="e-sand v-see" id="see" aria-labelledby="see-title"><div class="e-w">
<div class="e-top"><div><p class="e-k">Why it matters</p><h2 id="see-title">What each condition takes away, and what care gives back.</h2></div><p>Pick a condition. The picture shows the world the way it sees it, then the way it can be.</p></div>
<div class="v-conds" role="group" aria-label="Conditions"></div>
<div class="v-two">
<div class="es-view" data-fx="cataract"><img src="landing/photos/s-balloons.webp" alt="A colourful scene of hot air balloons, shown the way the chosen condition sees it and then clearly" loading="lazy"><i class="es-shade" aria-hidden="true"></i><span class="es-tag"></span></div>
<div class="v-text"><h3 class="v-part" aria-live="polite"></h3><p class="v-does"></p><p class="v-fix"></p><p class="v-btns"><button type="button" class="e-btn v-toggle">Show it treated</button><button type="button" class="e-btn v-book">See appointments</button></p></div>
</div>
</div></section>

<section class="e-day e-ways" id="ways" aria-labelledby="ways-title"><div class="e-w">
<div class="e-top"><div><p class="e-k">Ways we care for you</p><h2 id="ways-title">Choose the care you need. We look after the rest.</h2></div><p>Every way comes with the same written undertakings.</p></div>
<div class="e-three">
<article id="group">PINA<p class="e-k">Eye checks</p><h3>Clear answers in one visit.</h3><p>A vision test, eye pressure and a full examination, with glasses prescribed if you need them.</p><ul><li>Walk-ins welcome in clinic hours</li><li>Children and elders welcome</li><li>Your doctor named before you book</li></ul><div class="e-foot"><a class="e-btn" href="./contact" data-site="bookingUrl">Book appointment</a></div></article>
<article id="custom-trips">PINB<p class="e-k">Specialist care</p><h3>The right specialist for each part of the eye.</h3><p>Clinics for cataract, retina, glaucoma, cornea and children, on one record.</p><ul><li>Every specialty in one hospital</li><li>Referred the same day where possible</li><li>A written plan and one full price before you pay</li></ul><div class="e-foot"><a class="e-btn" href="#custom">Find a specialist</a></div></article>
<article id="privilege">PINC<p class="e-k">Surgery</p><h3>Planned around you, explained in full.</h3><p>Cataract, laser and retinal surgery, with each option and its cost set out before you decide.</p><ul><li>Your surgeon named before you pay</li><li>Insurance and cashless help</li><li>One coordinator from first visit to follow-up</li></ul><div class="e-foot"><a class="e-btn" href="#privilege-journeys">Plan a surgery</a></div></article>
</div></div></section>

<section class="e-day e-spec" id="specialities" aria-labelledby="spec-title"><div class="e-w">
<div class="e-top"><div><p class="e-k">Specialities</p><h2 id="spec-title">Every eye speciality under one roof.</h2></div><p>From a routine eye check to surgery at the back of the eye, with the specialist for each.</p></div>
<ul class="spec-grid">SPECGRID</ul>
</div></section>


<section class="e-sand" id="custom" aria-labelledby="custom-title"><div class="e-w">
<div class="e-top"><div><p class="e-k">Specialist care</p><h2 id="custom-title">Made for the eyes you look after.</h2></div><p>Good doctors, sensible treatment and honest prices. Tell us who it is for and what you have noticed.</p></div>
<div class="e-occ">
<a href="#talk">OCC1<span><b>For your parents</b>Cataract, glaucoma and diabetic eye checks.</span></a>
<a href="#talk">OCC2<span><b>For your children</b>Squint, lazy eye and first glasses.</span></a>
<a href="#talk">OCC3<span><b>For you</b>Screen strain, dry eye and laser for glasses.</span></a>
</div>
<div class="e-path">
<svg viewBox="0 0 1500 150" preserveAspectRatio="none" aria-hidden="true" focusable="false"><path class="way" d="M14 118C180 20 300 30 400 92S640 160 780 84 1060 0 1170 70s210 52 316-34" fill="none"/></svg>
<i class="fly" aria-hidden="true" data-plane></i>
<ol>
<li><i>i.</i><b>Tell us what you notice</b>Who it is for, what has changed and since when. Online, by phone or on WhatsApp.</li>
<li><i>ii.</i><b>Get a written plan</b>The diagnosis, the options and one full price.</li>
<li><i>iii.</i><b>Ask anything</b>Change it until it is right. You pay only when you approve.</li>
<li><i>iv.</i><b>Treatment looked after</b>Real people to call before and after.</li>
</ol>
</div>
<a class="e-btn" href="#talk">Book a specialist visit</a>
</div></section>

<section class="e-priv" id="privilege-journeys" aria-labelledby="priv-title">
PRIV
<div class="e-w"><div class="e-panel">
<p class="e-k">Surgery</p>
<h2 id="priv-title">For the operations that must go right.</h2>
<p>A parent's cataract, a child's squint, the laser you have thought about for years. We plan it with you and put every detail and price in writing before you decide.</p>
<dl><div><dt>Your surgeon</dt><dd>Named before you pay, and the one who examines you</dd></div><div><dt>On the day</dt><dd>A coordinator with you from arrival to going home</dd></div><div><dt>Afterwards</dt><dd>Follow-up visits and a direct line, included in the price</dd></div></dl>
<a class="e-btn gold" href="#talk">Plan a surgery</a>
</div></div>
</section>

<section class="e-places" id="places" aria-labelledby="places-title">
<div class="e-map"><div class="e-sheet">MAPPINS</div></div>
<div class="e-w"><div class="e-lists">
<p class="e-k">Follow the light</p>
<h2 id="places-title">Where we treat.</h2>
<p>Light crosses every part on its way to the back of the eye. Each part has its own clinic, and each clinic shows its next open appointment.</p>
LISTS
</div></div>
</section>

<section class="e-day e-under" id="undertakings" aria-labelledby="under-title"><div class="e-w e-two">
<div class="e-hold"><p class="e-k">Our undertakings</p><h2 id="under-title">What we commit to on every visit.</h2><p>They are part of your <a href="#talk">patient charter</a>, for eye checks, specialist care and surgery alike.</p></div>
<ol>UNDERS</ol>
</div></section>

<section class="e-sand" id="come" aria-labelledby="come-title"><div class="e-w">
<div class="e-top"><div><p class="e-k">Before you come</p><h2 id="come-title">What to know, and when not to wait.</h2></div></div>
<div class="eye-come">
<article class="urgent"><p class="e-k">Eye emergency</p><h3>Come straight in. Do not book.</h3><p>These need to be seen the same day:</p><ul><li>Sudden loss of vision, in one eye or both</li><li>An injury, or something stuck in the eye</li><li>A chemical splash: rinse with clean water first</li><li>Flashes and floaters with a dark curtain</li><li>A red eye with severe pain</li></ul><a class="e-btn gold" href="#talk">Call 080-2336 0953</a></article>
<article><p class="e-k">Paying for care</p><h3>Insurance and cashless.</h3><p>Our desk checks your cover and tells you what you will pay before any procedure.</p><ul><li>Cashless Mediclaim with the insurers listed</li><li>Karnataka Arogya Sanjeevini Scheme (KASS) for state government employees</li><li>Written estimate for every surgery</li></ul><a class="e-btn" href="./patients">Insurers we work with</a></article>
<article><p class="e-k">Finding us</p><h3>Vijayanagar and Nagadevanahalli, Bengaluru.</h3><p>Allow one to two hours for a first visit. Bring your glasses, old reports and someone to take you home, since drops can blur your sight for a few hours.</p><ul><li data-site="hoursShort"></li></ul><a class="e-btn" href="#locations">See both branches</a></article>
</div>
</div></section>

<section class="e-sand e-gal" id="hospital" aria-labelledby="gal-title"><div class="e-w">
<div class="e-top"><div><p class="e-k">Inside the hospital</p><h2 id="gal-title">Where you will be seen.</h2></div><p>Consulting rooms, diagnostics and operation theatres at our Vijayanagar and Nagadevanahalli branches.</p></div>
<ul class="gal-grid"><li><figure><img src="images/hospital/reception.webp" alt="Reception at the Vijayanagar hospital" width="1200" height="800" loading="lazy" decoding="async"><figcaption>Reception at the Vijayanagar hospital</figcaption></figure></li><li><figure><img src="images/hospital/operation-theatre.webp" alt="Operation theatre" width="1200" height="800" loading="lazy" decoding="async"><figcaption>Operation theatre</figcaption></figure></li><li><figure><img src="images/hospital/surgery-team.webp" alt="The surgical team at work" width="1200" height="800" loading="lazy" decoding="async"><figcaption>The surgical team at work</figcaption></figure></li><li><figure><img src="images/hospital/operating-microscope.webp" alt="Operating microscope" width="1200" height="800" loading="lazy" decoding="async"><figcaption>Operating microscope</figcaption></figure></li><li><figure><img src="images/hospital/diagnostics.webp" alt="Diagnostic imaging" width="1200" height="800" loading="lazy" decoding="async"><figcaption>Diagnostic imaging</figcaption></figure></li><li><figure><img src="images/hospital/laser.webp" alt="Laser treatment unit" width="1200" height="800" loading="lazy" decoding="async"><figcaption>Laser treatment unit</figcaption></figure></li><li><figure><img src="images/hospital/examination-room.webp" alt="Examination room" width="1200" height="800" loading="lazy" decoding="async"><figcaption>Examination room</figcaption></figure></li><li><figure><img src="images/hospital/modular-theatre.webp" alt="Modular operation theatre" width="1200" height="800" loading="lazy" decoding="async"><figcaption>Modular operation theatre</figcaption></figure></li><li><figure><img src="images/hospital/recovery.webp" alt="Recovery room" width="1200" height="800" loading="lazy" decoding="async"><figcaption>Recovery room</figcaption></figure></li><li><figure><img src="images/hospital/nagadevanahalli-consulting.webp" alt="Consulting room, Nagadevanahalli branch" width="1200" height="800" loading="lazy" decoding="async"><figcaption>Consulting room, Nagadevanahalli branch</figcaption></figure></li><li><figure><img src="images/hospital/nagadevanahalli-optical-store.webp" alt="Optical store, Nagadevanahalli branch" width="1200" height="800" loading="lazy" decoding="async"><figcaption>Optical store, Nagadevanahalli branch</figcaption></figure></li><li><figure><img src="images/hospital/neha-opticals.webp" alt="Neha Opticals, the in-house optical store" width="1200" height="800" loading="lazy" decoding="async"><figcaption>Neha Opticals, the in-house optical store</figcaption></figure></li></ul>
</div></section>

<section class="e-sand e-about" id="about" aria-labelledby="about-title"><div class="e-w e-two">
<div class="e-hold"><p class="e-k">About Vijaya Eye Clinic</p><h2 id="about-title">Caring for Bengaluru's eyes since 1985.</h2></div>
<div class="about-body"><p>Vijaya Eye Clinic was founded in Vijayanagar in 1985 by Dr. Vasant N Patil. It has grown into a super speciality eye hospital with two branches, six eye specialists and more than 1,00,000 surgeries performed.</p>
<p>Our mission is eye care built on precision, compassion and continuous innovation, and made accessible to the community we serve.</p>
<dl><div><dt>Certified</dt><dd>ISO 9001:2015 quality management, certificate JMIPL/2025/QMS/039, valid until March 2028. <a href="images/hospital/iso-9001-2015-certificate.webp">View the certificate</a></dd></div><div><dt>Neha Opticals</dt><dd>Our in-house optical store at the Vijayanagar hospital: frames, lenses, contact lenses and computerised eye testing. <a href="./opticals">About Neha Opticals</a></dd></div><div><dt>In the community</dt><dd>Free eye check-up camps, school eye health programmes and community workshops on eye care.</dd></div><div><dt>When the surgeon became the patient</dt><dd>Our founder chose his own team for his eye procedure at the Vijayanagar branch. <a href="https://www.youtube.com/watch?v=XtaEquqyQzI" rel="noopener">Watch the film</a></dd></div></dl></div>
</div></section>

<section class="e-day" id="people" aria-labelledby="people-title"><div class="e-w">
<div class="e-top"><div><p class="e-k">The people who look after you</p><h2 id="people-title">Six eye specialists, led by our founder.</h2></div><p>Experience across cataract, retina, glaucoma, cornea and children's eye care. <a href="./doctors">Meet the doctors</a></p></div>
<ul class="e-people">PEOPLE</ul>
</div></section>

<section class="e-day e-loc" id="locations" aria-labelledby="loc-title"><div class="e-w">
<div class="e-top"><div><p class="e-k">Our branches</p><h2 id="loc-title">Two branches in Bengaluru.</h2></div><p data-site="hoursShort"></p></div>
<div class="loc-grid">
<article><p class="e-k">Main branch</p><h3>Vijayanagar</h3><address><span data-site="address"></span><span data-site-optional><br><span data-site="landmark"></span></span></address><p class="loc-acts"><a class="e-btn" href="./contact" data-site="mobile" data-keep-text>Call the clinic</a><a class="e-btn line" href="./contact" data-site="mapUrl">Directions</a></p></article>
<article><p class="e-k">Branch clinic</p><h3>Nagadevanahalli</h3><address>12/2/B, Outer Ring Road, Bhuvaneshwari Nagar, Nagadevanahalli, Bengaluru, Karnataka 560060</address><p class="loc-acts"><a class="e-btn" href="tel:+917090001581">Call 70900 01581</a><a class="e-btn line" href="https://maps.google.com/?q=Vijaya+Eye+Clinic+Nagadevanahalli+Bangalore" rel="noopener">Directions</a></p></article>
</div></div></section>

<section class="e-day e-faq" id="faq" aria-labelledby="faq-title"><div class="e-w e-two">
<div class="e-hold"><p class="e-k">Questions people ask</p><h2 id="faq-title">Before your first visit.</h2><p>If yours is not here, <a href="#talk">ask us</a>. A person answers.</p></div>
<div class="faq-list">FAQS</div>
</div></section>

<section class="e-talk" id="talk" aria-labelledby="talk-title">
<img src="landing/earth/horizon.webp" alt="" loading="lazy">
<div class="e-w"><p class="e-k">Book a visit</p><h2 id="talk-title">Talk it through with us before you decide anything.</h2>
<p class="e-acts"><a class="e-btn gold" href="./contact" data-site="bookingUrl">Book appointment</a><a class="e-btn line" href="./contact">Contact the clinic</a></p>
<ul class="e-reach"><li data-site-optional><span>Landline</span><a href="./contact" data-site="phone"></a></li><li data-site-optional><span>Mobile</span><a href="./contact" data-site="mobile"></a></li><li data-site-optional><span>WhatsApp</span><a href="./contact" data-site="whatsapp"></a></li><li data-site-optional><span>Email</span><a href="./contact" data-site="email"></a></li><li data-site-optional><span>Hours</span><span data-site="hoursShort"></span></li></ul>
</div>
</section>
<div class="eye-bar"><a class="e-btn gold" href="./contact" data-site="bookingUrl">Book a visit</a><a class="e-btn line" href="./contact" data-site="phone" data-keep-text>Call the clinic</a></div>
</main>
</div>
<footer class="site">
<div class="footer-cols">
<div class="footer-brand"><img class="logo" src="assets/logo-mark.png" alt="" width="40" height="40"><span class="wordmark">Vijaya Eye Clinic</span><p>Super speciality eye hospital, Bengaluru. Since 1985.</p><ul class="reach"><li data-site-optional><a href="./contact" data-site="phone"></a></li><li data-site-optional><a href="./contact" data-site="mobile"></a></li><li data-site-optional><a href="./contact" data-site="email"></a></li><li class="hours" data-site-optional><span data-site="hoursShort"></span></li><li class="social"><a href="https://www.facebook.com/vijayaeyeclinic" rel="noopener">Facebook</a> · <a href="https://www.instagram.com/vijayaeyeclinic" rel="noopener">Instagram</a> · <a href="https://www.youtube.com/@vijayaeyeclinic" rel="noopener">YouTube</a></li></ul></div>
<nav aria-label="Explore"><h2>Explore</h2><ul><li><a href="./specialities">Specialities</a></li><li><a href="./doctors">Doctors</a></li><li><a href="./patients">Patients and visitors</a></li><li><a href="./opticals">Neha Opticals</a></li><li><a href="./international">International patients</a></li><li><a href="./contact">Contact</a></li></ul></nav>
<nav aria-label="Help"><h2>Help</h2><ul><li><a href="./about">About the clinic</a></li><li><a href="./about#careers">Careers</a></li><li><a href="#hospital">Inside the hospital</a></li><li><a href="#locations">Our branches</a></li><li><a href="#faq">Questions</a></li><li><a href="#come">Eye emergency</a></li><li><a href="./staff/">Staff login</a></li></ul></nav>

</div>
<div class="footer-bar"><div class="footer-mode"><span>Text size</span>SIZE<span>Appearance</span>MODE</div><p class="account-line"><a href="./privacy">Privacy</a> · <a href="./terms">Terms</a> · <a href="./refund">Refunds</a><br>Illustrative pictures on this page are AI-made or drawn, not photographs of patients.</p></div>
</footer>
<script src="assets/site-config.js"></script>
<script src="assets/site.js"></script>
<script src="landing/landing.js"></script>
</body>
</html>
'''


def build(doctors, specialities, faq):
    """Writes website/index.html. Called by build_website.py with the site's own content lists."""
    def face(d):
        photo = 'images/doctors/%s.jpg' % d[0]
        if os.path.exists(os.path.join(ROOT, photo)):
            return '<img class="face" src="%s" alt="" width="84" height="84" loading="lazy">' % photo
        return '<span class="ini" aria-hidden="true">%s</span>' % escape(d[1])
    people = ''.join('<li>%s<div><b>%s</b>%s<small>%s · %s · %s experience</small></div></li>'
                     % (face(d), escape(d[2]), escape(d[3]), escape(d[6].rstrip('.')), escape(d[4]), escape(d[5])) for d in doctors)
    grid = ''.join('<li><a href="./specialities#%s"><i>%02d</i><b>%s</b><span>%s</span></a></li>'
                   % (escape(k), n + 1, escape(t), escape(x)) for n, (k, t, x) in enumerate(specialities))
    faqs = ''.join('<details><summary>%s</summary><p>%s</p></details>' % (escape(q), escape(a)) for q, a in faq)
    page = html
    rep={'FAQS':faqs,'SIZE':SIZE,'BROWSE':''.join('<li><a href="%s">%s</a></li>' % b for b in browse),'MENUBIG':''.join('<li class="menu-big"><a href="%s">%s</a></li>' % b for b in browse),'MODE':MODE,'MAPPINS':mp,'LISTS':lists,'UNDERS':ul,'PEOPLE':people,'SPECGRID':grid,
     'PINA':pin('landing/photos/s-clinic.webp',True,'40% 50%'),'PINB':pin('landing/photos/s-macro.webp',True),'PINC':pin('landing/photos/s-eye.webp',True,'55% 50%'),
     'OCC1':lp('landing/photos/s-brown.webp','','52% 50%'),'OCC2':lp('landing/photos/s-eye.webp','','54% 50%'),'OCC3':lp('landing/photos/s-macro.webp'),'PRIV':lp('landing/photos/s-glow.webp','A close view of a glowing iris','50% 50%')}
    for k, v in rep.items():
        page = page.replace(k, v)
    with open(os.path.join(ROOT, 'index.html'), 'w') as f:
        f.write(page)
