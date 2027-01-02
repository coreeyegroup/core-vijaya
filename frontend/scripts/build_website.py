# Generates the Vijaya Eye Clinic website pages (static HTML) into frontend/website/.
# Run: python3 frontend/scripts/build_website.py
# Content lists (doctors, specialities, insurers, FAQ) are at the top. Do not edit the HTML by hand.
# Doctor photos: put a JPEG at website/images/doctors/<slug>.jpg (portrait, about 800x500) and re-run.
import json
import os
from html import escape

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'website')
os.chdir(ROOT)

MARK = ('<svg viewBox="0 0 48 48" aria-hidden="true"><circle cx="24" cy="24" r="22.5" fill="#0b2a4a"/>'
        '<path d="M8 24c4.2-6.6 9.6-10 16-10s11.8 3.4 16 10c-4.2 6.6-9.6 10-16 10S12.2 30.6 8 24z" fill="none" stroke="#fff" stroke-width="2.2" stroke-linejoin="round"/>'
        '<circle cx="24" cy="24" r="6.2" fill="#2fb3dd"/><circle cx="24" cy="24" r="2.6" fill="#04121f"/><circle cx="26.3" cy="21.7" r="1.2" fill="#fff"/></svg>')


def icon(paths):
    return f'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">{paths}</svg>'


EYE = '<path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z"/>'
ICONS = {
    'cataract': icon(EYE + '<circle cx="12" cy="12" r="3.6"/><path d="M10.4 10.6a2 2 0 0 1 2-1"/>'),
    'lasik': icon('<circle cx="12" cy="12" r="7"/><circle cx="12" cy="12" r="2.4"/><path d="M12 2v4M12 18v4M2 12h4M18 12h4"/>'),
    'retina': icon('<circle cx="12" cy="12" r="9"/><circle cx="15.5" cy="12" r="1.6"/><path d="M14 12c-3 0-4.5-2-6.5-4.5M14 12c-3 0-4.5 2-6.5 4.5M10.5 9.6 7 11.2M10.5 14.4 7 12.8"/>'),
    'glaucoma': icon('<path d="M4.2 16.5a8.5 8.5 0 1 1 15.6 0"/><path d="m12 13.5 4-5"/><circle cx="12" cy="13.5" r="1.4"/><path d="M6.5 12h1M16.5 12h1M12 6.5v1"/>'),
    'children': icon('<circle cx="7" cy="14" r="3.6"/><circle cx="17" cy="14" r="3.6"/><path d="M10.6 13.4c.8-.6 2-.6 2.8 0M3.4 13 2 9.5M20.6 13 22 9.5"/>'),
    'cornea': icon('<path d="M12 3s6 6.6 6 11a6 6 0 0 1-12 0c0-4.4 6-11 6-11z"/><path d="M9.5 14.5a2.6 2.6 0 0 0 2.5 2.5"/>'),
    'oculoplasty': icon('<path d="M3 13c2.5-4 5.5-6 9-6s6.5 2 9 6"/><path d="M5 15c2 2 4.4 3 7 3s5-1 7-3"/><circle cx="12" cy="13" r="2.4"/>'),
    'myopia': icon('<circle cx="7.5" cy="13" r="4"/><circle cx="16.5" cy="13" r="4"/><path d="M11.5 13h1M3.5 12 2 9.5M20.5 12 22 9.5"/>'),
    'vitrectomy': icon('<circle cx="12" cy="12" r="9"/><path d="m7 4.5 3.5 6M17 4.5l-3.5 6"/><circle cx="12" cy="14.5" r="2"/>'),
    'optometry': icon('<path d="M4 5h16v3H4zM6 11h12M8 14.5h8M10 18h4"/>'),
}
I_CLOCK = icon('<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>')
I_PHONE = icon('<path d="M5 3h3l2 5-2.5 1.5a11 11 0 0 0 7 7L16 14l5 2v3a2 2 0 0 1-2 2A17 17 0 0 1 3 5a2 2 0 0 1 2-2z"/>')
I_CHAT = icon('<path d="M20 11.5a8 8 0 0 1-11.8 7L4 20l1.5-4A8 8 0 1 1 20 11.5z"/><path d="M9 10.5h6M9 13.5h4"/>')
I_PIN = icon('<path d="M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21z"/><circle cx="12" cy="9.5" r="2.5"/>')
I_LOCK = icon('<rect x="5" y="10.5" width="14" height="10" rx="2"/><path d="M8 10.5V7.5a4 4 0 0 1 8 0v3"/>')
I_CAL = icon('<rect x="3.5" y="5" width="17" height="15.5" rx="2"/><path d="M3.5 10h17M8 3v4M16 3v4"/>')
STAR = '<svg viewBox="0 0 20 20" fill="currentColor" aria-hidden="true"><path d="m10 1.5 2.6 5.4 5.9.8-4.3 4.1 1 5.9L10 14.9l-5.2 2.8 1-5.9L1.5 7.7l5.9-.8z"/></svg>'

NAV = [('about', 'About'), ('specialities', 'Specialities'), ('doctors', 'Doctors'), ('patients', 'Patients and visitors'), ('contact', 'Contact')]

DOCTORS = [
    ('vasant-patil', 'VP', 'Dr. Vasant N Patil', 'Founder and Chief Ophthalmologist', 'MBBS, DO, MS (Ophthalmology), FVR', '40+ years',
     'Comprehensive ophthalmology, cataract and glaucoma.'),
    ('vishwanath', 'V', 'Dr. Vishwanath', 'Senior Vitreo-Retinal Surgeon', 'MBBS, DO, MS (Ophthalmology), FVR', '25+ years',
     'Vitreo-retinal surgery, diabetic retinopathy and macular disorders.'),
    ('sunil-kumar', 'SK', 'Dr. Sunil Kumar M', 'Consultant Ophthalmologist and Phaco Surgeon', 'MBBS, DOMS, DNB', '15+ years',
     'Phacoemulsification cataract surgery and refractive care.'),
    ('savitha', 'SC', 'Dr. Savitha C S', 'Consultant Ophthalmologist', 'MS (Ophthalmology), FVR', '20+ years',
     'Anterior segment, medical retina and diagnostics.'),
    ('chandana', 'CK', 'Dr. Chandana K M', 'Consultant Ophthalmologist', 'MBBS, MS (Ophthalmology)', '10+ years',
     'Cornea care and eye examinations for children.'),
    ('dhananjaya', 'DK', 'Dr. Dhananjaya K H', 'Consultant Cataract, Cornea and Refractive Surgeon', 'MS (Ophthalmology), FPRS', '8+ years',
     'Phacoemulsification, cornea and LASIK.'),
]

SPECIALITIES = [
    ('cataract', 'Cataract surgery', 'Stitchless micro-incision phacoemulsification as day-care surgery, with monofocal, toric and multifocal lens choices.'),
    ('lasik', 'LASIK and refractive surgery', 'Laser vision correction planned from corneal topography and thickness, for adults who want to be free of glasses.'),
    ('retina', 'Retina and diabetic eye care', 'Diabetic retinopathy, macular degeneration and retinal detachment, with OCT, angiography and retinal laser.'),
    ('glaucoma', 'Glaucoma', 'Early detection with pressure, optic nerve and visual field tests, and careful lifelong management.'),
    ('children', 'Children\'s eye care and squint', 'Refractive errors, lazy eye (amblyopia), squint and digital eye strain, assessed in a child-friendly way.'),
    ('cornea', 'Cornea, dry eye and eye examinations', 'Complete eye examinations, dry eye care, keratoconus, pterygium and corneal infections.'),
    ('oculoplasty', 'Oculoplasty: eyelids and tear ducts', 'Drooping eyelids, watering eyes from a blocked tear duct, eyelid lumps and eyelid surgery.'),
    ('myopia', 'Myopia control', 'Slowing the increase of short sight in children and teenagers, and comfortable glasses for screen work.'),
    ('vitrectomy', 'Vitrectomy surgery', 'Micro-incision surgery inside the eye for retinal detachment, bleeding into the eye and macular holes.'),
    ('optometry', 'Optometry and contact lenses', 'Eyesight testing, glasses prescriptions and contact lens fitting by qualified optometrists.'),
]

INSURERS = ['Star Health Insurance', 'Aditya Birla Health Insurance', 'HDFC ERGO', 'ICICI Lombard', 'Bajaj Allianz', 'Niva Bupa', 'Care Health Insurance',
            'United India Insurance', 'National Insurance', 'The Oriental Insurance', 'The New India Assurance', 'ManipalCigna',
            'Medi Assist TPA', 'Vidal Health TPA', 'Paramount Health', 'Heritage Health', 'Family Health Plan (FHPL)']

FACILITIES = [
    ('Micro-incision phacoemulsification', 'Cataract removal through an incision of about 2.2 mm, for a quicker recovery.'),
    ('High-definition OCT', 'Cross-sectional scans of the retina, macula and optic nerve.'),
    ('Fundus fluorescein angiography', 'Maps blood flow in the retina, and leakage from diabetic eye disease.'),
    ('Automated visual fields', 'Humphrey field analysis to detect early loss of side vision in glaucoma.'),
    ('Tonometry and pachymetry', 'Eye pressure and corneal thickness, measured without touching the eye.'),
    ('Modular operation theatres', 'Sterile suites with HEPA filtration, operating microscopes and autoclave sterilisation.'),
]

FAQ = [
    ('Where is the clinic?', 'At #2, PV Plaza, 5th Main Road, MC Layout, Vijayanagar, opposite Sarvajna Bus Stop near the Govindarajanagar signal. It is about five minutes from Vijayanagar Metro Station, and BMTC buses from Majestic, Market and Rajajinagar stop in front of the clinic.'),
    ('Do I need an appointment?', 'Walk-ins are welcome during clinic hours. A quick call or WhatsApp message helps us confirm the doctor\'s timings and shortens your wait.'),
    ('How long does a consultation take?', 'Usually one to two hours, including vision and pressure tests. If the doctor dilates your pupils to examine the retina, allow more time and do not drive yourself home.'),
    ('Is cataract surgery done as day-care?', 'Yes. After optical biometry to choose the lens, phacoemulsification is done as day-care surgery, with monofocal, toric and multifocal lenses from Zeiss and Alcon. You go home the same day and come back for a review.'),
    ('Can I find out whether LASIK suits me?', 'Yes. Pre-LASIK tests include corneal topography, corneal thickness (pachymetry) and a dilated retina examination.'),
    ('Is cashless treatment available?', 'Yes, with the insurers and TPAs listed on this website. Our Mediclaim desk helps with the documents and the pre-authorisation.'),
    ('Do you see children?', 'Yes: children\'s consultations, screening for refractive errors, treatment for lazy eye (amblyopia) and squint evaluation.'),
]

DETAIL = {
    'cataract': ('A cataract is a clouding of the eye\'s natural lens, most often with age. Vision becomes dim or hazy, colours fade, and lights cause glare, especially at night.',
                 ['<strong>Assessment:</strong> vision, a slit-lamp examination of the lens, and optical biometry to calculate the power of the lens implant.',
                  '<strong>Surgery:</strong> stitchless, blade-free micro-incision phacoemulsification as day-care surgery. The cloudy lens is replaced with a clear intraocular lens.',
                  '<strong>Lens choices:</strong> monofocal lenses for clear distance vision, toric lenses that also correct astigmatism, and multifocal lenses for distance and near, from Zeiss and Alcon. The counsellor explains each option and its cost.',
                  '<strong>Recovery:</strong> eye drops for a few weeks, a review the next day, and new glasses once the eye has settled.'],
                 ['Optical biometry', 'Day-care phacoemulsification', 'Monofocal, toric and multifocal lenses', 'Cashless Mediclaim']),
    'lasik': ('Laser vision correction reshapes the cornea to correct short sight, long sight and astigmatism, for adults whose glasses power has been stable.',
              ['<strong>Suitability tests:</strong> corneal topography, corneal thickness (pachymetry) and a dilated retina examination.',
               '<strong>Contact lens wearers:</strong> stop wearing them for the period advised before the tests.',
               '<strong>Procedure:</strong> a few minutes for each eye under numbing drops; vision usually improves within a day or two.',
                 '<strong>If LASIK is not suitable:</strong> surface laser (PRK) or an implantable lens (ICL) may be advised instead.'],
              ['Corneal topography', 'Pachymetry', 'Dilated retina check', 'Same-day procedure']),
    'retina': ('The retina is the light-sensitive layer at the back of the eye. Many of its diseases need prompt, specialist care.',
               ['<strong>Diabetic retinopathy:</strong> diabetes can damage the retina\'s blood vessels without symptoms. Everyone with diabetes should have a dilated retina examination every year.',
                '<strong>Macular degeneration:</strong> a blurred or distorted patch in the centre of vision, usually after 50.',
                '<strong>Retinal tears and detachment:</strong> new floaters, flashes of light or a curtain over vision need to be examined the same day.',
                '<strong>Diagnostics and treatment:</strong> OCT scans, fundus fluorescein angiography, retinal laser and vitreo-retinal surgery.',
                 '<strong>Treatment:</strong> retinal laser, injections into the eye (anti-VEGF) for swelling at the macula, and vitrectomy surgery when needed.'],
               ['HD OCT', 'Fundus fluorescein angiography', 'Retinal laser', 'Vitreo-retinal surgery']),
    'glaucoma': ('Glaucoma damages the optic nerve, usually because the pressure inside the eye is too high. Side vision is lost first, slowly and painlessly. Lost vision cannot be restored, but further loss can usually be prevented.',
                 ['<strong>Who should be checked:</strong> everyone over 40, and earlier with a family history of glaucoma, diabetes, high myopia or long-term steroid use.',
                  '<strong>Tests:</strong> eye pressure, examination of the optic nerve, automated visual fields and OCT.',
                  '<strong>Treatment:</strong> daily eye drops for most people, laser or surgery when needed, and regular reviews for life.',
                 '<strong>Laser and surgery:</strong> laser treatment (SLT) or glaucoma surgery (trabeculectomy) when drops alone do not control the pressure.'],
                 ['Non-contact tonometry', 'Humphrey visual fields', 'Optic nerve OCT', 'Lifelong follow-up']),
    'children': ('Children rarely complain about their eyesight. Early examination protects their vision for life.',
                 ['<strong>Bring your child if they</strong> hold books close, squint or tilt their head, have a turning eye, rub their eyes often, or have headaches after school or screen time.',
                  '<strong>We assess</strong> refractive errors, lazy eye (amblyopia), squint and digital eye strain.',
                  '<strong>Treatment</strong> includes glasses, patching and exercises for amblyopia, and squint correction when needed.'],
                 ['Vision screening', 'Amblyopia therapy', 'Squint evaluation', 'Spectacles for children']),
    'cornea': ('A complete eye examination checks your vision, glasses power, eye pressure, and the health of the front and back of the eye.',
               ['<strong>Dry eye:</strong> tear-film assessment and treatment for gritty, burning or watering eyes.',
                '<strong>Cornea:</strong> pterygium management and treatment of corneal infections.',
                '<strong>Spectacles:</strong> your prescription after the doctor\'s examination, with in-house optical dispensing.',
                 '<strong>Keratoconus:</strong> corneal topography to detect it early, corneal cross-linking (C3R) to stop it progressing, and corneal transplant surgery when needed.'],
               ['Comprehensive examination', 'Dry eye assessment', 'Keratoconus and cross-linking', 'In-house optical']),
    'oculoplasty': ('Oculoplasty is the care of the eyelids, the tear drainage system and the tissues around the eye, for both function and appearance.',
                    ['<strong>Drooping eyelid (ptosis):</strong> surgery to lift a lid that covers part of the pupil.',
                     '<strong>Watering eyes:</strong> tests of the tear duct, and tear-duct surgery (DCR) when the duct is blocked, for adults and children.',
                     '<strong>Eyelid lumps and styes:</strong> minor procedures in the clinic for a chalazion or a recurrent stye.',
                     '<strong>Eyelid surgery:</strong> removal of excess or loose eyelid skin (blepharoplasty), and repair after injury.'],
                    ['Ptosis surgery', 'Tear-duct (DCR) surgery', 'Chalazion and stye care', 'Eyelid surgery']),
    'myopia': ('Myopia, or short sight, happens when the eye grows too long, so distant objects blur. In children it often increases year by year.',
               ['<strong>Assessment:</strong> refraction with drops, and measurement of the length of the eye to track how fast it is changing.',
                '<strong>Slowing the increase:</strong> low-dose atropine eye drops, special spectacle lenses, and overnight reshaping contact lenses (orthokeratology) where suitable.',
                '<strong>Who should come:</strong> children whose glasses power changes often or who cannot read the board, and young adults whose short sight is still increasing.',
                '<strong>Screen work:</strong> advice on habits, and glasses made for the working distance of a computer.'],
               ['Eye-length measurement', 'Low-dose atropine', 'Myopia-control lenses', 'Orthokeratology']),
    'vitrectomy': ('Vitrectomy is microsurgery to remove the vitreous gel from inside the eye when it is cloudy, filled with blood, or pulling on the retina.',
                   ['<strong>When it is needed:</strong> retinal detachment, bleeding into the eye from diabetic retinopathy, a macular hole or membrane, lens fragments left after cataract surgery, and serious eye injury.',
                    '<strong>Before surgery:</strong> OCT scans, B-scan ultrasound and wide-field pictures of the retina.',
                    '<strong>Surgery:</strong> micro-incision vitrectomy through 23G or 25G openings that seal without stitches, with laser and a gas or oil fill when required, as day-care surgery under local anaesthesia.',
                    '<strong>Afterwards:</strong> the surgeon explains head positioning, drops and review visits, which vary with the condition treated.'],
                   ['Micro-incision vitrectomy', 'OCT and B-scan', 'Retinal laser', 'Day-care surgery']),
    'optometry': ('Optometry is the first step of eye care: measuring how well you see, prescribing glasses or contact lenses, and finding problems that need a doctor.',
                  ['<strong>Eyesight test:</strong> computerised refraction, eye pressure measured without contact, and a slit-lamp check of the front of the eye.',
                   '<strong>Contact lenses:</strong> fitting of soft, toric, rigid gas-permeable and scleral lenses, with training in wear and care.',
                   '<strong>Screen users:</strong> tear-film tests for dry eye and lenses made for your working distance.',
                   '<strong>Who should come:</strong> anyone with blurred vision, frequent headaches, glare when driving at night, or discomfort with contact lenses.'],
                  ['Computerised eye testing', 'Contact lens fitting', 'Dry eye screening', 'Spectacles at Neha Opticals']),
}

LINKS = {'cataract': 'About cataract surgery', 'lasik': 'About LASIK', 'retina': 'About retina care', 'glaucoma': 'About glaucoma',
         'children': 'About children\'s eye care', 'cornea': 'About eye examinations', 'oculoplasty': 'About oculoplasty', 'myopia': 'About myopia control',
         'vitrectomy': 'About vitrectomy', 'optometry': 'About optometry'}

URGENT = '''<aside class="urgent" id="emergency" aria-labelledby="urgent-title">
          <h3 id="urgent-title">When to seek help immediately</h3>
          <ul>
            <li>Sudden loss or dimming of vision in one or both eyes.</li>
            <li>A sudden shower of floaters, flashes of light, or a curtain over part of your vision.</li>
            <li>An injury to the eye, or a chemical splash: rinse with clean water for 15 minutes on the way.</li>
            <li>A painful red eye with headache, nausea or haloes around lights.</li>
          </ul>
          <p>Call the clinic, or go to the nearest emergency department.</p>
        </aside>'''

CONTACT_FACTS = '''<dl class="facts">
            <div class="row"><dt>Address</dt><dd data-site="address"></dd></div>
            <div class="row" data-site-optional><dt>Landmark</dt><dd data-site="landmark"></dd></div>
            <div class="row" data-site-optional><dt>Timings</dt><dd data-site="hours"></dd></div>
            <div class="row" data-site-optional><dt>Landline</dt><dd><a href="#" data-site="phone"></a></dd></div>
            <div class="row" data-site-optional><dt>Mobile and WhatsApp</dt><dd><a href="#" data-site="mobile"></a></dd></div>
            <div class="row" data-site-optional><dt>Email</dt><dd><a href="#" data-site="email"></a></dd></div>
          </dl>
          <div class="contact-actions">
            <a class="button" href="./contact" data-site="bookingUrl">''' + I_CAL + '''Book an appointment</a>
            <a class="button outline" href="#" data-site="whatsapp" data-keep-text>''' + I_CHAT + '''WhatsApp us</a>
            <a class="button outline" href="#" data-site="mapUrl">''' + I_PIN + '''Get directions</a>
          </div>'''

BAND = '''    <section class="band" aria-labelledby="band-title">
      <div class="wrap">
        <div>
          <h2 id="band-title">Book your eye examination</h2>
          <p>Monday to Saturday, 9:00 am to 9:30 pm. Walk-ins are welcome; booking ahead shortens your wait.</p>
        </div>
        <div class="actions">
          <a class="button light" href="./contact" data-site="bookingUrl">''' + I_CAL + '''Book an appointment</a>
          <a class="button ghost" href="./contact" data-site="phone" data-keep-text>''' + I_PHONE + '''Call the clinic</a>
        </div>
      </div>
    </section>'''


# ------------------------------------------------------------------ the shell every page shares
# One header, one footer and one set of styles for every page. Each speciality, doctor and branch has its own page.
SITE_NAME = 'Vijaya Eye Clinic'
HEAD_PHOTO = {'specialities.html': 'theatre', 'doctors.html': 'team', 'patients.html': 'reception', 'contact.html': 'reception',
              'about.html': 'reception', 'opticals.html': 'opticals', 'international.html': 'diagnostics', 'privacy.html': 'exam',
              'terms.html': 'exam', 'refund.html': 'exam', 'branch-vijayanagar.html': 'reception', 'branch-nagadevanahalli.html': 'branch2'}
CARE_PHOTO = {'cataract': 'microscope', 'lasik': 'laser', 'retina': 'diagnostics', 'glaucoma': 'diagnostics', 'children': 'exam', 'cornea': 'exam',
              'oculoplasty': 'theatre', 'myopia': 'exam', 'vitrectomy': 'modular', 'optometry': 'opticals'}
# Which doctors treat what, read from each doctor's own listed areas of work. The clinic should confirm this list.
SPEC_DOCTORS = {'cataract': ['vasant-patil', 'sunil-kumar', 'dhananjaya'], 'lasik': ['dhananjaya', 'sunil-kumar'], 'retina': ['vishwanath', 'savitha'],
                'glaucoma': ['vasant-patil'], 'children': ['chandana'], 'cornea': ['chandana', 'dhananjaya'], 'oculoplasty': [], 'myopia': [],
                'vitrectomy': ['vishwanath'], 'optometry': []}
BRANCHES = [('branch-vijayanagar', 'Vijayanagar', 'Main hospital'), ('branch-nagadevanahalli', 'Nagadevanahalli', 'Branch hospital')]
I_SEARCH = icon('<circle cx="11" cy="11" r="6.5"/><path d="m16 16 4.5 4.5"/>')
I_DOC = icon('<circle cx="12" cy="8" r="3.6"/><path d="M5 20a7 7 0 0 1 14 0"/>')
I_GRID = icon('<rect x="4" y="4" width="6.5" height="6.5" rx="1.5"/><rect x="13.5" y="4" width="6.5" height="6.5" rx="1.5"/><rect x="4" y="13.5" width="6.5" height="6.5" rx="1.5"/><rect x="13.5" y="13.5" width="6.5" height="6.5" rx="1.5"/>')
I_CARD = icon('<rect x="3" y="5.5" width="18" height="13" rx="2"/><path d="M3 10h18M7 15h4"/>')

MENU = [
    ('specialities', 'Specialities', 'wide', [(f'care-{s}', n) for s, n, _ in SPECIALITIES] + [('specialities', 'All specialities and conditions')]),
    ('doctors', 'Doctors', '', []),
    ('contact', 'Locations', '', [(b, f'{n} ({kind.lower()})') for b, n, kind in BRANCHES] + [('contact', 'Contact and directions')]),
    ('patients', 'Patients', '', [('patients', 'Your visit'), ('patients#insurance', 'Cashless Mediclaim'), ('patients#faq', 'Questions'),
                                  ('opticals', 'Neha Opticals'), ('international', 'International patients')]),
    ('about', 'About', '', []),
]
SEARCH_INDEX = []   # filled as pages are written; saved as assets/search-index.js


def nav_html(current):
    out = []
    for key, label, cls, items in MENU:
        cur = ' aria-current="page"' if key == current else ''
        if items:
            links = ''.join('<a href="./%s"%s>%s</a>' % (k, ' class="all"' if n.startswith('All ') else '', escape(n)) for k, n in items)
            out.append(f'        <div class="item has-menu"><a class="top" href="./{key}"{cur}>{label}</a><div class="menu {cls}">{links}</div></div>')
        else:
            out.append(f'        <div class="item"><a class="top" href="./{key}"{cur}>{label}</a></div>')
    return '\n'.join(out)


def page(file, title, description, current, body, ld=None, find=None):
    """Writes one page. ld: facts for search engines (schema.org). find: (name, kind, words) for the site search."""
    if file in HEAD_PHOTO:
        body = body.replace('<div class="page-head">', '<div class="page-head ph-%s">' % HEAD_PHOTO[file], 1)
    if find:
        SEARCH_INDEX.append({'t': find[0], 'k': find[1], 'u': './' + ('' if file == 'index.html' else file[:-5]), 'w': find[2]})
    data = f'\n  <script type="application/ld+json">{json.dumps(ld, ensure_ascii=False)}</script>' if ld else ''
    html = f'''<!doctype html>
<html lang="en-IN">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>{title}</title>
  <meta name="description" content="{description}">
  <meta property="og:title" content="{title}">
  <meta property="og:description" content="{description}">
  <meta property="og:type" content="website">
  <meta property="og:site_name" content="{SITE_NAME}">
  <meta property="og:locale" content="en_IN">
  <meta name="theme-color" content="#0b1a3b">
  <link rel="icon" href="./assets/mark.svg" type="image/svg+xml">
  <link rel="preload" href="./fonts/fraunces-latin-wght-normal.woff2" as="font" type="font/woff2" crossorigin>
  <link rel="stylesheet" href="./assets/site.css">
  <script src="./assets/site-config.js" defer></script>
  <script src="./assets/search-index.js" defer></script>
  <script src="./assets/site.js" defer></script>{data}
</head>
<body>
  <a class="skip" href="#main">Skip to content</a>
  <div class="utility">
    <div class="wrap">
      <span data-site-optional>Appointments <a href="#" data-site="phone"></a></span>
      <span data-site-optional class="hide-small">WhatsApp <a href="#" data-site="whatsapp"></a></span>
      <span data-site-optional class="hide-small" data-site="hoursShort"></span>
      <a class="push emergency" href="./contact#emergency">Eye emergency</a>
    </div>
  </div>
  <header class="site-header">
    <div class="wrap">
      <a class="brand" href="./" aria-label="Vijaya Eye Clinic"><img class="logo" src="./assets/logo-mark.png" alt="" width="50" height="50"><span><span class="name">Vijaya Eye Clinic</span><span class="tag">Super-speciality eye hospital · Since 1985</span></span></a>
      <button class="menu-button" type="button" aria-expanded="false" aria-controls="site-nav">Menu</button>
      <nav class="nav" id="site-nav" aria-label="Main">
{nav_html(current)}
        <button class="search-button" type="button" data-search-open aria-label="Search the website">{I_SEARCH}</button>
        <a class="button" href="./contact" data-site="bookingUrl">Book appointment</a>
      </nav>
    </div>
  </header>
  <main id="main">
{body}
  </main>
  <div class="search" data-search hidden>
    <div class="box" role="dialog" aria-modal="true" aria-label="Search the website">
      <div class="field"><input type="search" placeholder="Search doctors, conditions and pages" aria-label="Search" autocomplete="off"><button class="close" type="button" data-search-close>Close</button></div>
      <ul></ul>
      <p class="none" hidden>Nothing found. Call the clinic and we will help you.</p>
    </div>
  </div>
  <div class="mobile-bar">
    <a class="button light" href="./contact" data-site="bookingUrl">Book a visit</a>
    <a class="button ghost" href="./contact" data-site="phone" data-keep-text>Call</a>
    <a class="button ghost" href="./contact" data-site="whatsapp" data-keep-text>WhatsApp</a>
  </div>
  <footer class="site-footer">
    <div class="wrap">
      <div>
        <p class="fbrand"><img class="logo" src="./assets/logo-mark.png" alt="" width="46" height="46">Vijaya Eye Clinic</p>
        <p>Super-speciality eye care in Vijayanagar, Bengaluru, since 1985.</p>
        <p data-site="address"></p>
        <a class="cert" href="./about">ISO 9001:2015 certified quality management</a>
      </div>
      <div>
        <h4>Care</h4>
        <ul>
          <li><a href="./specialities">Specialities and conditions</a></li>
          <li><a href="./doctors">Doctors</a></li>
          <li><a href="./specialities#technology">Technology</a></li>
          <li><a href="./opticals">Neha Opticals</a></li>
          <li><a href="./international">International patients</a></li>
        </ul>
      </div>
      <div>
        <h4>Patients</h4>
        <ul>
          <li><a href="./patients">Your visit</a></li>
          <li><a href="./patients#insurance">Cashless Mediclaim</a></li>
          <li><a href="./patients#faq">Questions</a></li>
          <li><a href="./branch-vijayanagar">Vijayanagar hospital</a></li>
          <li><a href="./branch-nagadevanahalli">Nagadevanahalli branch</a></li>
          <li><a href="./about">About the clinic</a></li>
          <li><a href="./about#careers">Careers</a></li>
        </ul>
      </div>
      <div>
        <h4>Contact</h4>
        <ul>
          <li data-site-optional><a href="#" data-site="phone"></a></li>
          <li data-site-optional><a href="#" data-site="whatsapp" data-keep-text>WhatsApp</a></li>
          <li data-site-optional><a href="#" data-site="email"></a></li>
          <li><a href="https://www.facebook.com/vijayaeyeclinic" rel="noopener">Facebook</a> · <a href="https://www.instagram.com/vijayaeyeclinic" rel="noopener">Instagram</a> · <a href="https://www.youtube.com/@vijayaeyeclinic" rel="noopener">YouTube</a></li>
          <li><a href="./staff/">Staff login</a></li>
        </ul>
      </div>
      <p class="legal"><a href="./privacy">Privacy</a> · <a href="./terms">Terms</a> · <a href="./refund">Refunds</a><br>© <span id="year">2027</span> Vijaya Eye Clinic, Bengaluru. The information on this website is general and does not replace an examination by an eye doctor.</p>
    </div>
  </footer>
</body>
</html>
'''
    open(file, 'w').write(html)


def specialities_grid(tag='h3'):
    return '\n'.join(f'''          <article class="speciality" id="{slug}">
            <div class="icon">{ICONS[slug]}</div>
            <{tag}>{name}</{tag}>
            <p>{desc}</p>
            <a href="./care-{slug}">{LINKS[slug]}</a>
          </article>''' for slug, name, desc in SPECIALITIES)


DOCTOR_TAGS = [('cataract', ['cataract', 'phaco']), ('retina', ['retina', 'retinal', 'macular']), ('glaucoma', ['glaucoma']),
               ('cornea', ['cornea']), ('refractive', ['refractive', 'lasik']), ('general', ['comprehensive', 'anterior segment', 'examination'])]
DOCTOR_FILTER = '''<div class="filter" role="group" aria-label="Show doctors by area of care">
          <button type="button" data-filter="" aria-pressed="true">All doctors</button>
          <button type="button" data-filter="cataract" aria-pressed="false">Cataract</button>
          <button type="button" data-filter="retina" aria-pressed="false">Retina</button>
          <button type="button" data-filter="glaucoma" aria-pressed="false">Glaucoma</button>
          <button type="button" data-filter="cornea" aria-pressed="false">Cornea</button>
          <button type="button" data-filter="refractive" aria-pressed="false">LASIK and refractive</button>
        </div>'''


def doctor_photo(slug):
    photo = f'images/doctors/{slug}.jpg'
    return photo if os.path.exists(photo) else None


def doctors_grid():
    out = []
    for slug, mono, name, role, quals, years, focus in DOCTORS:
        photo = doctor_photo(slug)
        img = f'<img src="./{photo}" alt="" loading="lazy">' if photo else f'<span class="monogram" aria-hidden="true">{mono}</span>'
        text = (role + ' ' + focus).lower()
        tags = ' '.join(t for t, words in DOCTOR_TAGS if any(w in text for w in words))
        out.append(f'''          <article class="doctor" data-tags="{tags}">
            <div class="portrait">{img}</div>
            <div class="body">
              <h3><a href="./dr-{slug}">{name}</a></h3>
              <p class="role">{role}</p>
              <p class="focus">{focus}</p>
              <span class="years">{quals} · {years}</span>
            </div>
          </article>''')
    return '\n'.join(out)


def mini_doctors(slugs):
    by = {d[0]: d for d in DOCTORS}
    rows = []
    for s in slugs:
        d = by[s]
        photo = doctor_photo(s)
        img = f'<img src="./{photo}" alt="" width="64" height="64" loading="lazy">' if photo else '<span></span>'
        rows.append(f'              <li><a href="./dr-{s}">{img}<span><b>{d[2]}</b><span>{d[3]}</span></span></a></li>')
    return '<ul class="mini-doctors">\n' + '\n'.join(rows) + '\n            </ul>'


def tech_list():
    return '\n'.join(f'          <li><strong>{n}</strong><span>{d}</span></li>' for n, d in FACILITIES)


def insurers(indent='          '):
    return '\n'.join(f'{indent}<li>{i}</li>' for i in INSURERS)


VISIT_STEPS = '''<ol class="steps">
          <li><h3>Call or message</h3><p>Call or WhatsApp to confirm the doctor's timings, or tell reception you are on your way. Walk-ins are welcome.</p></li>
          <li><h3>Registration and tests</h3><p>Register at the front desk; an optometrist checks your vision, glasses power and eye pressure.</p></li>
          <li><h3>Consultation</h3><p>A senior specialist examines your eyes with the slit lamp, and dilates the pupils when needed.</p></li>
          <li><h3>Your plan</h3><p>The doctor explains the diagnosis and treatment, your spectacle prescription, or surgery and cashless Mediclaim.</p></li>
        </ol>'''

CHECKLIST = '''<ul class="checklist">
            <li>Original health insurance card or e-card</li>
            <li>Government photo ID (Aadhaar or PAN card)</li>
            <li>Past consultation papers and test reports</li>
            <li>Policy document with the policy number</li>
          </ul>'''

# ------------------------------------------------------------------ home
# The first screen's lens (#fx-stage) is the place reserved for a visual effect to be added later.
def fig(src, cap):
    return f'          <li><figure><img src="./images/hospital/{src}.webp" alt="{cap}" width="1200" height="800" loading="lazy" decoding="async"><figcaption>{cap}</figcaption></figure></li>'


GALLERY = '\n'.join(fig(s, c) for s, c in [
    ('reception', 'Reception at the Vijayanagar hospital'), ('operation-theatre', 'Operation theatre'), ('operating-microscope', 'Operating microscope'),
    ('diagnostics', 'Diagnostic imaging'), ('laser', 'Laser treatment unit'), ('examination-room', 'Examination room'),
    ('recovery', 'Recovery room'), ('nagadevanahalli-consulting', 'Consulting room, Nagadevanahalli branch')])

# See what the patient sees: the clinic's own reception, as it looks with each condition.
VIEWS = [
    ('normal', 'Clear sight', 'Clear sight', 'This is the reception at our Vijayanagar hospital, seen with healthy eyes. Choose a condition to see how it changes the view.', None, None),
    ('cataract', 'Cataract', 'With a cataract', 'The lens inside the eye turns cloudy. Sight becomes hazy and dull, colours fade and lights glare, most of all at night.', 'cataract', 'About cataract surgery'),
    ('glaucoma', 'Glaucoma', 'With advanced glaucoma', 'Side vision is lost first, slowly and without pain, while the centre stays clear. Lost sight does not return, so early testing matters.', 'glaucoma', 'About glaucoma'),
    ('diabetic', 'Diabetic eye disease', 'With diabetic eye disease', 'Diabetes damages the small blood vessels of the retina. Dark patches and blurred areas appear, and may come and go.', 'retina', 'About retina care'),
    ('macular', 'Macular degeneration', 'With macular degeneration', 'The centre of sight blurs or darkens, so faces and print are hard to see, while side vision remains.', 'retina', 'About retina care'),
    ('myopia', 'Short sight', 'With uncorrected short sight', 'Distant things are blurred and near things stay clear. Glasses, contact lenses or laser correction restore sharp distance vision.', 'lasik', 'About LASIK'),
]
viewer_buttons = ''.join(f'<button type="button" data-view="{k}" aria-pressed="{"true" if k == "normal" else "false"}">{b}</button>' for k, b, *_ in VIEWS)
viewer_says = ''
for k, b, cap, text, care, more in VIEWS:
    link = f'<a class="text-link" href="./care-{care}">{more}</a>' if care else ''
    hide = '' if k == 'normal' else ' hidden'
    viewer_says += f'\n            <div data-for="{k}" data-caption="{cap}"{hide}><h3>{cap}</h3><p>{text}</p>{link}</div>'
VIEWER = f'''<div class="viewer" data-viewer data-view="normal">
          <figure class="stage"><img src="./images/hospital/reception.webp" alt="The reception at the Vijayanagar hospital" width="1200" height="800" loading="lazy"><span class="veil"></span><figcaption aria-live="polite">Clear sight</figcaption></figure>
          <div>
            <div class="chips" role="group" aria-label="Choose a condition">{viewer_buttons}</div>
            <div class="says">{viewer_says}
            </div>
            <p class="note">An illustration of typical symptoms, which differ from person to person. Only an eye examination can tell what is affecting your sight.</p>
          </div>
        </div>'''

# The eye as a map: each part links to the speciality that treats it.
EYE_PARTS = [('lids', 'oculoplasty', 'Eyelids and tear ducts', 'Oculoplasty'), ('cornea', 'cornea', 'Cornea', 'Cornea and dry eye'), ('lens', 'cataract', 'Lens', 'Cataract surgery'),
             ('vitreous', 'vitrectomy', 'Vitreous', 'Vitrectomy surgery'), ('retina', 'retina', 'Retina and macula', 'Retina and diabetic eye care'), ('nerve', 'glaucoma', 'Optic nerve', 'Glaucoma')]
EYE_SVG = '''<svg viewBox="0 0 720 460" role="img" aria-label="A side view of the eye. Light enters through the cornea on the left, passes the lens, crosses the vitreous and lands on the retina at the back.">
            <circle class="globe" cx="390" cy="230" r="170"/>
            <path class="iris" d="M288 112 L296 158M288 348 L296 302"/>
            <path class="ray" d="M20 170 L318 214 L556 230M20 230 L556 230M20 290 L318 246 L556 230"/>
            <a href="./care-oculoplasty" data-part="lids"><path class="part" d="M150 128 Q196 58 292 40M150 332 Q196 402 292 420"/><text x="96" y="104">Eyelids</text></a>
            <a href="./care-cornea" data-part="cornea"><path class="part" d="M272 108 Q158 230 272 352"/><text x="96" y="236">Cornea</text></a>
            <a href="./care-cataract" data-part="lens"><ellipse class="part fill" cx="322" cy="230" rx="27" ry="72"/><text x="302" y="336">Lens</text></a>
            <a href="./care-vitrectomy" data-part="vitreous"><circle class="part fill" cx="440" cy="230" r="82"/><text x="408" y="206">Vitreous</text></a>
            <a href="./care-retina" data-part="retina"><path class="part" d="M430 76 A158 158 0 0 1 430 384"/><text x="574" y="118">Retina</text></a>
            <a href="./care-glaucoma" data-part="nerve"><path class="part" d="M546 268 L668 318"/><text x="600" y="356">Optic nerve</text></a>
          </svg>'''
eye_rows = '\n'.join(f'            <li><a href="./care-{care}" data-part="{p}"><b>{part}</b><span>{treat}</span><i aria-hidden="true">→</i></a></li>' for p, care, part, treat in EYE_PARTS)
EYE_MAP = f'''<div class="eye-map" data-eye-map>
          {EYE_SVG}
          <ol>
{eye_rows}
          </ol>
        </div>'''

BRANCH_CARDS = '''<div class="branches">
          <article class="branch">
            <img src="./images/hospital/reception.webp" alt="" width="1200" height="800" loading="lazy">
            <div class="in">
              <span class="label">Main hospital</span>
              <h3>Vijayanagar</h3>
              <address><span data-site="address"></span></address>
              <p class="contact-actions"><a class="button" href="./branch-vijayanagar">Timings and directions</a> <a class="button outline" href="./contact" data-site="phone" data-keep-text>Call</a></p>
            </div>
          </article>
          <article class="branch">
            <img src="./images/hospital/nagadevanahalli-consulting.webp" alt="" width="1200" height="800" loading="lazy">
            <div class="in">
              <span class="label">Branch hospital</span>
              <h3>Nagadevanahalli</h3>
              <address>No. 12/2/B, Outer Ring Road<br>Bhuvaneshwari Nagar, Nagadevanahalli<br>Bengaluru, Karnataka 560060</address>
              <p class="contact-actions"><a class="button" href="./branch-nagadevanahalli">Timings and directions</a> <a class="button outline" href="tel:+917090001581">Call</a></p>
            </div>
          </article>
        </div>'''

HOSPITAL_LD = {'@context': 'https://schema.org', '@type': ['Hospital', 'MedicalClinic'], 'name': SITE_NAME, 'medicalSpecialty': 'Ophthalmology', 'foundingDate': '1985',
               'founder': {'@type': 'Person', 'name': 'Dr. Vasant N Patil'}, 'telephone': '+91-80-23360953',
               'address': {'@type': 'PostalAddress', 'streetAddress': '#2, PV Plaza, 5th Main Road, MC Layout, Vijayanagar', 'addressLocality': 'Bengaluru',
                           'addressRegion': 'Karnataka', 'postalCode': '560040', 'addressCountry': 'IN'},
               'openingHours': 'Mo-Sa 09:00-21:30',
               'department': [{'@type': 'MedicalClinic', 'name': 'Vijaya Eye Clinic, Nagadevanahalli', 'telephone': '+91-7090001581',
                               'address': {'@type': 'PostalAddress', 'streetAddress': 'No. 12/2/B, Outer Ring Road, Bhuvaneshwari Nagar, Nagadevanahalli',
                                           'addressLocality': 'Bengaluru', 'addressRegion': 'Karnataka', 'postalCode': '560060', 'addressCountry': 'IN'}}]}

page('index.html', 'Vijaya Eye Clinic | Super-speciality eye hospital in Vijayanagar, Bengaluru',
     'Vijaya Eye Clinic, Bengaluru: cataract, LASIK, retina, glaucoma, cornea and children\'s eye care by senior ophthalmologists since 1985. Two branches. Cashless Mediclaim.',
     'home', f'''    <section class="hero" aria-labelledby="hero-title">
      <div class="wrap">
        <div>
          <p class="place">Super-speciality eye hospital · Bengaluru · Since 1985</p>
          <h1 id="hero-title">Clear sight, in the care of <em>senior specialists.</em></h1>
          <p class="lead">Cataract, LASIK, retina, glaucoma, cornea and children's eye care, with advanced diagnostics and modular operation theatres under one roof.</p>
          <div class="actions">
            <a class="button" href="./contact" data-site="bookingUrl">{I_CAL}Book an appointment</a>
            <a class="button outline" href="./doctors">{I_DOC}Find a doctor</a>
          </div>
        </div>
        <div class="lens" id="fx-stage" data-fx="off">
          <div class="glass"><img src="./images/hero.webp" srcset="./images/hero-1064.webp 1064w, ./images/hero.webp 1774w" sizes="(max-width: 860px) 80vw, 520px" alt="" width="1774" height="887" fetchpriority="high"></div>
          <span class="tick a"><b>1985</b> Founded in Vijayanagar</span>
          <span class="tick b"><b>6</b> eye specialists</span>
          <span class="tick c"><b>ISO</b> 9001:2015 certified</span>
        </div>
      </div>
    </section>

    <nav class="routes" aria-label="Quick links">
      <div class="wrap">
        <ul>
          <li><a href="./contact" data-site="bookingUrl">{I_CAL}<strong>Book an appointment</strong><span>Online, in a minute</span></a></li>
          <li><a href="./doctors">{I_DOC}<strong>Find a doctor</strong><span>Six eye specialists</span></a></li>
          <li><a href="./specialities">{I_GRID}<strong>Specialities</strong><span>Conditions and treatments</span></a></li>
          <li><a href="./contact">{I_PIN}<strong>Locations</strong><span>Vijayanagar and Nagadevanahalli</span></a></li>
          <li><a href="./patients#insurance">{I_CARD}<strong>Cashless Mediclaim</strong><span>{len(INSURERS)} insurers and TPAs</span></a></li>
        </ul>
      </div>
    </nav>

    <section class="section" aria-labelledby="spec-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="spec-title">Every eye speciality, under one roof</h2></div>
          <p>Each patient is examined by a senior specialist after a complete work-up of vision and eye pressure.</p>
        </div>
        <div class="specialities">
{specialities_grid()}
        </div>
      </div>
    </section>

    <section class="section tint" aria-labelledby="see-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="see-title">See what the patient sees</h2></div>
          <p>Eye conditions are easier to recognise when you can see them. This is our own reception, as it looks with each one.</p>
        </div>
        {VIEWER}
      </div>
    </section>

    <section class="section" aria-labelledby="doc-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="doc-title">Six specialists, led by our founder</h2></div>
          <a class="more" href="./doctors">All doctors and their areas of care</a>
        </div>
        <div class="doctors">
{doctors_grid()}
        </div>
      </div>
    </section>

    <section class="section dark" aria-labelledby="map-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="map-title">The eye, part by part</h2></div>
          <p>Light passes through each part of the eye on its way to the retina. Choose a part to see who treats it here.</p>
        </div>
        {EYE_MAP}
      </div>
    </section>

    <section class="section" aria-labelledby="inside-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="inside-title">Inside the hospital</h2></div>
          <p>Consulting rooms, diagnostics and operation theatres at our Vijayanagar and Nagadevanahalli hospitals.</p>
        </div>
        <ul class="gallery">
{GALLERY}
        </ul>
      </div>
    </section>

    <section class="section tint" aria-labelledby="tech-title">
      <div class="wrap tech">
        <div class="intro">
          <span class="rule"></span>
          <h2 id="tech-title">Diagnostics and surgery under one roof</h2>
          <p>Accurate diagnosis comes first. Our imaging and testing equipment lets the doctor stage a condition precisely and plan surgery with confidence.</p>
          <a class="text-link" href="./specialities#technology">Technology and facilities</a>
        </div>
        <ul>
{tech_list()}
        </ul>
      </div>
    </section>

    <section class="section" aria-labelledby="visit-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="visit-title">Your visit</h2></div>
          <a class="more" href="./patients">What to bring, surgery day and insurance</a>
        </div>
        {VISIT_STEPS}
      </div>
    </section>

    <section class="section tint" aria-labelledby="branch-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="branch-title">Two hospitals in Bengaluru</h2></div>
          <p>The main hospital in Vijayanagar, and a branch on the Outer Ring Road at Nagadevanahalli.</p>
        </div>
        {BRANCH_CARDS}
      </div>
    </section>

    <section class="section" aria-label="Eye emergency">
      <div class="wrap">
        {URGENT}
      </div>
    </section>
{BAND}''', ld=HOSPITAL_LD, find=('Home', 'Page', 'vijaya eye clinic home'))

# ------------------------------------------------------------------ specialities
# Conditions named in the speciality texts above, each pointing at the speciality that treats it.
CONDITIONS = [('Amblyopia (lazy eye)', 'children'), ('Astigmatism', 'lasik'), ('Bleeding into the eye', 'vitrectomy'), ('Blocked tear duct (watering eye)', 'oculoplasty'),
              ('Cataract', 'cataract'), ('Contact lens fitting', 'optometry'), ('Corneal infection', 'cornea'), ('Diabetic retinopathy', 'retina'),
              ('Digital eye strain', 'children'), ('Drooping eyelid', 'oculoplasty'), ('Dry eye', 'cornea'), ('Eyelid lumps', 'oculoplasty'),
              ('Glaucoma', 'glaucoma'), ('Keratoconus', 'cornea'), ('Macular degeneration', 'retina'), ('Macular hole', 'vitrectomy'),
              ('Pterygium', 'cornea'), ('Retinal detachment', 'vitrectomy'), ('Short sight (myopia) in children', 'myopia'), ('Short sight and long sight in adults', 'lasik'),
              ('Squint', 'children')]
SPEC_NAME = {s: n for s, n, _ in SPECIALITIES}
az = '\n'.join(f'          <li><a href="./care-{s}">{escape(c)}<span>{SPEC_NAME[s]}</span></a></li>' for c, s in CONDITIONS)

page('specialities.html', 'Specialities | Vijaya Eye Clinic, Bengaluru',
     'Cataract surgery, LASIK, retina and diabetic eye care, glaucoma, children\'s eye care and squint, cornea and dry eye at Vijaya Eye Clinic, Bengaluru.',
     'specialities', f'''    <div class="page-head">
      <div class="wrap">
        <p class="crumbs"><a href="./">Home</a> / Specialities</p>
        <h1>Specialities</h1>
        <p>Ten specialities, each with its own page: what the condition is, how it is diagnosed and treated, and which of our doctors you will see.</p>
      </div>
    </div>
    <section class="section" aria-label="All specialities">
      <div class="wrap">
        <div class="specialities">
{specialities_grid('h2')}
        </div>
      </div>
    </section>
    <section class="section dark" aria-labelledby="map-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="map-title">The eye, part by part</h2></div>
          <p>Light passes through each part of the eye on its way to the retina. Choose a part to see who treats it here.</p>
        </div>
        {EYE_MAP}
      </div>
    </section>
    <section class="section" id="conditions" aria-labelledby="az-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="az-title">Conditions, A to Z</h2></div>
          <p>Look for the name your doctor used, or the problem you have noticed.</p>
        </div>
        <ul class="az">
{az}
        </ul>
      </div>
    </section>
    <section class="section tint" id="technology" aria-labelledby="tech-title">
      <div class="wrap tech">
        <div class="intro">
          <span class="rule"></span>
          <h2 id="tech-title">Technology and facilities</h2>
          <p>Diagnostics for accurate staging and surgical planning, and operation theatres run to NABH guidelines.</p>
        </div>
        <ul>
{tech_list()}
        </ul>
      </div>
    </section>
{BAND}''', find=('Specialities', 'Page', 'specialities conditions treatments technology'))

# One page for each speciality.
for slug, name, summary in SPECIALITIES:
    intro, points, glance = DETAIL[slug]
    pts = '\n'.join(f'            <li>{p}</li>' for p in points)
    gl = '\n'.join(f'              <li>{g}</li>' for g in glance)
    docs = SPEC_DOCTORS[slug]
    who = mini_doctors(docs) if docs else '<p>Please call or message the clinic, and we will tell you which doctor sees this condition and on which days.</p>'
    others = '\n'.join(f'          <li><a href="./care-{s}">{n}</a></li>' for s, n, _ in SPECIALITIES if s != slug)
    related = [c for c, s in CONDITIONS if s == slug]
    ld = {'@context': 'https://schema.org', '@type': 'MedicalWebPage', 'name': name, 'about': {'@type': 'MedicalSpecialty', 'name': 'Ophthalmology'},
          'description': summary, 'publisher': {'@type': 'Hospital', 'name': SITE_NAME}}
    page(f'care-{slug}.html', f'{name} | Vijaya Eye Clinic, Bengaluru', escape(summary, quote=True), 'specialities',
         f'''    <div class="page-head ph-{CARE_PHOTO[slug]}">
      <div class="wrap">
        <p class="crumbs"><a href="./">Home</a> / <a href="./specialities">Specialities</a> / {name}</p>
        <p class="kicker">Speciality</p>
        <h1>{name}</h1>
        <p>{summary}</p>
        <div class="actions">
          <a class="button" href="./contact" data-site="bookingUrl">{I_CAL}Book an appointment</a>
          <a class="button outline" href="./contact" data-site="whatsapp" data-keep-text>{I_CHAT}Ask on WhatsApp</a>
        </div>
      </div>
    </div>
    <section class="section">
      <div class="wrap care">
        <div>
          <p class="intro">{intro}</p>
          <span class="rule"></span>
          <h2>Assessment and treatment</h2>
          <ul class="points">
{pts}
          </ul>
          <span class="rule"></span>
          <h2>Doctors for this speciality</h2>
          {who}
        </div>
        <aside>
          <div class="glance">
            <h3>At a glance</h3>
            <ul>
{gl}
            </ul>
          </div>
          <div class="glance">
            <h3>Before you come</h3>
            <ul>
              <li><a href="./patients">Your visit, step by step</a></li>
              <li><a href="./patients#insurance">Cashless Mediclaim</a></li>
              <li><a href="./contact#emergency">When to seek help immediately</a></li>
            </ul>
          </div>
        </aside>
      </div>
    </section>
    <section class="section tint" aria-labelledby="other-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="other-title">Other specialities</h2></div>
          <a class="more" href="./specialities#conditions">Conditions, A to Z</a>
        </div>
        <ul class="others">
{others}
        </ul>
      </div>
    </section>
{BAND}''', ld=ld, find=(name, 'Speciality', (summary + ' ' + ' '.join(related)).lower()))
for c, s in CONDITIONS:
    SEARCH_INDEX.append({'t': c, 'k': 'Condition · ' + SPEC_NAME[s], 'u': f'./care-{s}', 'w': c.lower()})

# ------------------------------------------------------------------ doctors
page('doctors.html', 'Doctors | Vijaya Eye Clinic, Bengaluru',
     'The ophthalmologists of Vijaya Eye Clinic, Vijayanagar, Bengaluru: cataract, retina, glaucoma, cornea and refractive surgeons.',
     'doctors', f'''    <div class="page-head">
      <div class="wrap">
        <p class="crumbs"><a href="./">Home</a> / Doctors</p>
        <h1>Our doctors</h1>
        <p>Consultations are led by senior ophthalmologists. Choose a doctor to see their training and areas of care.</p>
      </div>
    </div>
    <section class="section">
      <div class="wrap">
        {DOCTOR_FILTER}
        <div class="doctors">
{doctors_grid()}
        </div>
      </div>
    </section>
{BAND}''', find=('Doctors', 'Page', 'doctors ophthalmologists surgeons team'))

# One page for each doctor.
for slug, mono, name, role, quals, years, focus in DOCTORS:
    photo = doctor_photo(slug)
    portrait = f'<figure class="portrait"><img src="./{photo}" alt="{escape(name)}" width="960" height="600"></figure>' if photo else ''
    treats = [s for s, _, _ in SPECIALITIES if slug in SPEC_DOCTORS[s]]
    tags = ''.join(f'<li><a href="./care-{s}">{SPEC_NAME[s]}</a></li>' for s in treats) or '<li><span>General eye care</span></li>'
    ld = {'@context': 'https://schema.org', '@type': 'Physician', 'name': name, 'jobTitle': role, 'medicalSpecialty': 'Ophthalmology',
          'worksFor': {'@type': 'Hospital', 'name': SITE_NAME}}
    page(f'dr-{slug}.html', f'{name}, {role} | Vijaya Eye Clinic', escape(f'{name}, {role} at Vijaya Eye Clinic, Bengaluru. {focus}', quote=True), 'doctors',
         f'''    <div class="page-head ph-exam">
      <div class="wrap">
        <p class="crumbs"><a href="./">Home</a> / <a href="./doctors">Doctors</a> / {name}</p>
        <p class="kicker">{role}</p>
        <h1>{name}</h1>
        <p>{focus}</p>
        <div class="actions">
          <a class="button" href="./contact" data-site="bookingUrl">{I_CAL}Book an appointment</a>
          <a class="button outline" href="./contact" data-site="phone" data-keep-text>{I_PHONE}Call the clinic</a>
        </div>
      </div>
    </div>
    <section class="section">
      <div class="wrap profile">
        {portrait}
        <div>
          <h2>Areas of care</h2>
          <ul class="taglist">{tags}</ul>
          <h2>Qualifications</h2>
          <p>{quals}</p>
          <h2>Experience</h2>
          <p>{years} in practice.</p>
          <h2>Consulting days</h2>
          <p>Please call or WhatsApp the clinic to confirm the days and the branch at which {name} is consulting this week.</p>
          <p class="contact-actions"><a class="button outline" href="./contact" data-site="whatsapp" data-keep-text>{I_CHAT}WhatsApp the clinic</a> <a class="button outline" href="./doctors">All doctors</a></p>
        </div>
      </div>
    </section>
{BAND}''', ld=ld, find=(name, 'Doctor', (role + ' ' + focus + ' ' + quals).lower()))

# ------------------------------------------------------------------ patients
faq = '\n'.join(f'''          <details>
            <summary>{q}</summary>
            <p>{a}</p>
          </details>''' for q, a in FAQ)
page('patients.html', 'Patients and visitors | Vijaya Eye Clinic, Bengaluru',
     'Your visit to Vijaya Eye Clinic: what to bring, the consultation, surgery day, cashless Mediclaim and common questions.',
     'patients', f'''    <div class="page-head">
      <div class="wrap">
        <p class="crumbs"><a href="./">Home</a> / Patients and visitors</p>
        <h1>Patients and visitors</h1>
        <p>What to bring, what happens at the clinic, surgery day, and cashless treatment.</p>
        <nav class="toc" aria-label="On this page"><a href="#visit">Your visit</a><a href="#bring">What to bring</a><a href="#surgery">Surgery day</a><a href="#insurance">Cashless Mediclaim</a><a href="#faq">Questions</a></nav>
      </div>
    </div>
    <section class="section" id="visit" aria-labelledby="v-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="v-title">Your visit</h2></div>
          <p>Allow one to two hours. If your pupils are dilated, bring someone to accompany you.</p>
        </div>
        {VISIT_STEPS}
      </div>
    </section>
    <section class="section tint">
      <div class="wrap two-col">
        <div class="prose" id="bring">
          <span class="rule"></span>
          <h2>What to bring</h2>
          <ul>
            <li>Your current glasses, and contact lens details if you wear them.</li>
            <li>Earlier eye reports and prescriptions, and your patient number if you have visited before.</li>
            <li>A list of the medicines you take, including eye drops, and any allergies.</li>
            <li>Someone to accompany you if your pupils may be dilated: vision stays blurred for a few hours.</li>
          </ul>
        </div>
        <div class="prose" id="surgery">
          <span class="rule"></span>
          <h2>Surgery day</h2>
          <ul>
            <li>Follow the fasting instructions you are given; take your usual medicines unless the doctor advised otherwise.</li>
            <li>Come with an adult who can take you home, without make-up around the eyes.</li>
            <li>Before surgery the team confirms your consent, marks the eye, checks blood pressure and sugar, and dilates the pupil.</li>
            <li>After surgery: use the drops as prescribed, wear the shield at night, do not rub the eye, and come for your review.</li>
          </ul>
        </div>
      </div>
    </section>
    <section class="section" id="insurance" aria-labelledby="i-title">
      <div class="wrap insurance">
        <div>
          <span class="rule"></span>
          <h2 id="i-title">Cashless Mediclaim</h2>
          <p class="lead">Tell reception or the counsellor at the start that you are insured. Our Mediclaim desk handles the documents and the pre-authorisation with your insurer or TPA. Bring:</p>
          {CHECKLIST}
        </div>
        <div>
          <ul class="insurers">
{insurers()}
          </ul>
          <p class="insurers-note">Coverage depends on your policy. Cash, UPI and cards are also accepted.</p>
        </div>
      </div>
    </section>
    <section class="section tint" id="cashless" aria-labelledby="cl-title">
      <div class="wrap two-col">
        <div>
          <span class="rule"></span>
          <h2 id="cl-title">How cashless treatment works</h2>
          <ol class="steps stack">
            <li><strong>Book your appointment</strong><span>Online, by phone, or at the clinic.</span></li>
            <li><strong>Show your policy</strong><span>Give your insurance card to the Mediclaim desk. They request approval from your insurer or TPA.</span></li>
            <li><strong>Consultation and treatment</strong><span>You have your procedure once the approval arrives.</span></li>
            <li><strong>Settlement</strong><span>The desk settles the bill with the insurer. You pay only what your policy does not cover.</span></li>
          </ol>
        </div>
        <div>
          <span class="rule"></span>
          <h2>Karnataka Arogya Sanjeevini Scheme (KASS)</h2>
          <p class="lead">Vijaya Eye Clinic treats Karnataka state government employees and their dependent family members under KASS, the state scheme run through the Suvarna Arogya Suraksha Trust (SAST).</p>
          <ul class="checklist">
            <li>Cashless eye care and surgery for eligible employees</li>
            <li>Cover for dependent family members</li>
            <li>Bring your employee ID and scheme card</li>
            <li>Ask for the KASS helpdesk at reception</li>
          </ul>
        </div>
      </div>
    </section>
    <section class="section tint" id="faq" aria-labelledby="f-title">
      <div class="wrap insurance">
        <div>
          <span class="rule"></span>
          <h2 id="f-title">Questions</h2>
          <p class="lead">Anything else? Call or message the clinic.</p>
        </div>
        <div class="faq">
{faq}
        </div>
      </div>
    </section>
{BAND}''')

# ------------------------------------------------------------------ contact
page('contact.html', 'Contact and directions | Vijaya Eye Clinic, Bengaluru',
     'Address, phone, WhatsApp, timings and directions for Vijaya Eye Clinic, MC Layout, Vijayanagar, Bengaluru.',
     'contact', f'''    <div class="page-head">
      <div class="wrap">
        <p class="crumbs"><a href="./">Home</a> / Contact</p>
        <h1>Contact and directions</h1>
        <p>Five minutes from Vijayanagar Metro Station. BMTC buses from Majestic, Market and Rajajinagar stop in front of the clinic.</p>
      </div>
    </div>
    <section class="section">
      <div class="wrap contact-grid">
        <div>
          {CONTACT_FACTS}
        </div>
        {URGENT}
      </div>
    </section>
    <section class="section tint" id="nagadevanahalli" aria-labelledby="ng-title">
      <div class="wrap two-col">
        <div>
          <span class="rule"></span>
          <h2 id="ng-title">Nagadevanahalli branch</h2>
          <p class="lead">Our second hospital, on the Outer Ring Road at Bhuvaneshwari Nagar, with parking at the door.</p>
          <dl class="facts">
            <div class="row"><dt>Address</dt><dd>No. 12/2/B, Outer Ring Road<br>Bhuvaneshwari Nagar, Nagadevanahalli<br>Bengaluru, Karnataka 560060</dd></div>
            <div class="row"><dt>Phone</dt><dd><a href="tel:+917090001581">+91 70900 01581</a></dd></div>
            <div class="row"><dt>Timings</dt><dd>Please call the branch to confirm today's timings.</dd></div>
            <div class="row"><dt>Services</dt><dd>Cataract surgery, computerised eye testing, children's eye care, retina checks for diabetes, urgent eye care, and an optical store.</dd></div>
          </dl>
          <p class="contact-actions"><a class="button" href="./branch-nagadevanahalli">Branch page</a> <a class="button outline" href="tel:+917090001581">Call the branch</a> <a class="button outline" href="https://maps.google.com/?q=Vijaya+Eye+Clinic+Nagadevanahalli+Bangalore" rel="noopener">Get directions</a></p>
        </div>
        <figure class="photo"><img src="./images/hospital/nagadevanahalli-consulting.webp" alt="Consulting room at the Nagadevanahalli branch" width="1200" height="800" loading="lazy"></figure>
      </div>
    </section>
    <section class="section">
      <div class="wrap">
        <div class="staff-box">
          <div>
            <h2>Clinic staff</h2>
            <p>Doctors, optometrists, nurses, counsellors and office staff sign in to the clinic system here.</p>
          </div>
          <a class="button" href="./staff/">{I_LOCK}Staff login</a>
        </div>
      </div>
    </section>''')

# Pages added from the clinic's previous website (January 2027): about, opticals, international patients and the three policies.
page('about.html', 'About | Vijaya Eye Clinic, Bengaluru', 'Vijaya Eye Clinic: founded in Vijayanagar in 1985, its vision, mission and values, community work and careers.', 'about', '    <div class="page-head">\n      <div class="wrap">\n        <p class="crumbs"><a href="./">Home</a> / About</p>\n        <h1>About Vijaya Eye Clinic</h1>\n        <p>A super-speciality eye hospital in Bengaluru, founded in Vijayanagar in 1985 by Dr. Vasant N Patil.</p>\n      </div>\n    </div>\n    <section class="section">\n      <div class="wrap two-col">\n        <div>\n          <span class="rule"></span>\n          <h2>Our story</h2>\n          <p class="lead">Vijaya Eye Clinic began in Vijayanagar in 1985. It has grown into a super-speciality eye hospital with two branches and a team of six eye specialists.</p>\n          <p>The hospital covers routine eye examinations, cataract and refractive surgery, retina and vitreous surgery, glaucoma, cornea, children\'s eye care, oculoplasty and optometry, with an in-house optical store.</p>\n          <dl class="facts">\n            <div class="row"><dt>Founded</dt><dd>1985, by Dr. Vasant N Patil</dd></div>\n            <div class="row"><dt>Branches</dt><dd>Vijayanagar and Nagadevanahalli, Bengaluru</dd></div>\n            <div class="row"><dt>Certified</dt><dd>ISO 9001:2015 quality management, certificate JMIPL/2025/QMS/039, valid until March 2028. <a href="./images/hospital/iso-9001-2015-certificate.webp">View the certificate</a></dd></div>\n          </dl>\n        </div>\n        <figure class="photo"><img class="logo-full" src="./assets/logo-full.webp" alt="Vijaya Eye Clinic, superspeciality eye hospital, since 1985, established by Dr. Vasant N Patil" width="709" height="296"><img src="./images/hospital/reception.webp" alt="Reception at the Vijayanagar hospital" width="1200" height="800" loading="lazy"></figure>\n      </div>\n    </section>\n    <section class="section tint" aria-labelledby="vm-title">\n      <div class="wrap">\n        <div class="section-head"><div><span class="rule"></span><h2 id="vm-title">Vision, mission and values</h2></div><p>What guides the way we work.</p></div>\n        <div class="specialities">\n          <article class="speciality"><h3>Vision</h3><p>To stand for excellence and compassion in eye care.</p></article>\n          <article class="speciality"><h3>Mission</h3><p>Eye care built on precision, compassion and continuous innovation.</p></article>\n          <article class="speciality"><h3>Goal</h3><p>To keep raising the standard of eye care through innovation, accessibility and community engagement.</p></article>\n          <article class="speciality"><h3>Excellence</h3><p>The same high standard in every service, from an eye examination to complex surgery.</p></article>\n          <article class="speciality"><h3>Compassion</h3><p>Care given with empathy, in a setting where every patient feels heard.</p></article>\n          <article class="speciality"><h3>Transparency</h3><p>Open discussion of treatment options and of what treatment will cost.</p></article>\n        </div>\n      </div>\n    </section>\n    <section class="section" id="community" aria-labelledby="co-title">\n      <div class="wrap two-col">\n        <div>\n          <span class="rule"></span>\n          <h2 id="co-title">In the community</h2>\n          <p class="lead">Our work goes beyond the hospital, with free and subsidised eye care for people who would otherwise go without.</p>\n          <ul class="checklist">\n            <li>Free eye check-up camps with local organisations</li>\n            <li>School eye health programmes to find vision problems early</li>\n            <li>Community workshops on prevention and regular eye checks</li>\n          </ul>\n        </div>\n        <div id="careers">\n          <span class="rule"></span>\n          <h2>Careers</h2>\n          <p class="lead">We welcome applications from ophthalmologists, optometrists, nurses, counsellors and front-office staff.</p>\n          <ul class="checklist">\n            <li>Work alongside experienced eye surgeons</li>\n            <li>Training, workshops and conference opportunities</li>\n            <li>Health cover, and eye care for you and your family</li>\n          </ul>\n          <p>To ask about current openings, <a href="./contact">contact the clinic</a> with your CV.</p>\n        </div>\n      </div>\n    </section>')
page('opticals.html', 'Neha Opticals | Vijaya Eye Clinic, Bengaluru', 'Neha Opticals, the optical store inside Vijaya Eye Clinic, Vijayanagar: frames, lenses, contact lenses and eye testing.', '', '    <div class="page-head">\n      <div class="wrap">\n        <p class="crumbs"><a href="./">Home</a> / Neha Opticals</p>\n        <h1>Neha Opticals</h1>\n        <p>The optical store inside Vijaya Eye Clinic, Vijayanagar. Have your eyes tested and choose your glasses in one visit.</p>\n      </div>\n    </div>\n    <section class="section">\n      <div class="wrap two-col">\n        <div>\n          <span class="rule"></span>\n          <h2>Glasses and lenses</h2>\n          <ul class="checklist">\n            <li>Spectacle frames and sunglasses for adults</li>\n            <li>Progressive and bifocal lenses</li>\n            <li>Anti-glare and blue-cut lenses for screen work</li>\n            <li>Prescription sunglasses, photochromic lenses and coatings</li>\n            <li>Sturdy, flexible frames for children</li>\n            <li>Contact lenses and lens care solutions</li>\n            <li>New lenses fitted to your own frame</li>\n          </ul>\n          <p>Lenses are made to the prescription from your eye test at the clinic, and the optician checks the fit with you.</p>\n          <p class="contact-actions"><a class="button" href="tel:+919611750592">Call 96117 50592</a> <a class="button outline" href="./contact">Find the clinic</a></p>\n        </div>\n        <figure class="photo"><img src="./images/hospital/neha-opticals.webp" alt="Neha Opticals at Vijaya Eye Clinic" width="1200" height="800" loading="lazy"><img src="./images/hospital/nagadevanahalli-optical-store.webp" alt="Optical store at the Nagadevanahalli branch" width="1200" height="800" loading="lazy"></figure>\n      </div>\n    </section>')
page('international.html', 'International patients | Vijaya Eye Clinic, Bengaluru', 'Eye care in Bengaluru for patients travelling from abroad: case review, cost estimate, visa letter and follow-up by video.', '', '    <div class="page-head">\n      <div class="wrap">\n        <p class="crumbs"><a href="./">Home</a> / International patients</p>\n        <h1>International patients</h1>\n        <p>Vijaya Eye Clinic treats patients who travel to Bengaluru for eye care. Write to us before you travel and we will plan your visit with you.</p>\n      </div>\n    </div>\n    <section class="section">\n      <div class="wrap two-col">\n        <div>\n          <span class="rule"></span>\n          <h2>How we help</h2>\n          <ul class="checklist">\n            <li>A coordinator as your single point of contact</li>\n            <li>Review of your reports and a cost estimate before you travel</li>\n            <li>Video consultation before arrival and after you return home</li>\n            <li>Help with the documents needed for a medical visa</li>\n            <li>Help arranging a stay near the hospital</li>\n            <li>Interpreters where needed</li>\n          </ul>\n        </div>\n        <div>\n          <span class="rule"></span>\n          <h2>Your visit, step by step</h2>\n          <ol class="steps stack">\n            <li><strong>Write to us</strong><span>Send your medical history and recent eye reports.</span></li>\n            <li><strong>Medical review</strong><span>A specialist reviews your case and sends a treatment plan with a cost estimate.</span></li>\n            <li><strong>Travel planning</strong><span>We help with the visa letter and with your stay.</span></li>\n            <li><strong>Treatment</strong><span>Examination and treatment at the hospital, with your coordinator.</span></li>\n            <li><strong>Follow-up</strong><span>Review before you leave, and by video once you are home.</span></li>\n          </ol>\n          <p class="contact-actions"><a class="button" href="./contact" data-site="whatsapp" data-keep-text>WhatsApp us</a> <a class="button outline" href="./contact">Contact the clinic</a></p>\n        </div>\n      </div>\n    </section>')
page('privacy.html', 'Privacy policy | Vijaya Eye Clinic', 'How Vijaya Eye Clinic collects, uses and protects personal information.', '', '    <div class="page-head">\n      <div class="wrap">\n        <p class="crumbs"><a href="./">Home</a> / Privacy policy</p>\n        <h1>Privacy policy</h1>\n        <p>How Vijaya Eye Clinic collects, uses and protects your personal information, in line with Section 43A of the Information Technology Act 2000 and the rules made under it.</p>\n      </div>\n    </div>\n    <section class="section">\n      <div class="wrap prose">\n        <h2>What we collect</h2>\n        <p>To care for you we need to know who you are. We collect:</p>\n        <ul>\n          <li>Contact details: mobile number, phone, email</li>\n          <li>Personal details: gender, nationality, date of birth, address</li>\n          <li>Health information: medical history, prescriptions and clinical records</li>\n          <li>Service history and payment records</li>\n          <li>Anything you choose to tell us by email or in person</li>\n        </ul>\n        <h2>How we use it</h2>\n        <p>We use your information to provide clinical care, to send appointment reminders and messages about your care, to ask for feedback, and to improve our services. We also use it, without your name, for statistics.</p>\n        <h2>Payments</h2>\n        <p>Payments made online are handled on secure, encrypted payment gateway pages. We do not store your card details.</p>\n        <h2>This website</h2>\n        <p>This website does not use cookies and does not load anything from other websites. Our server keeps standard technical logs, such as IP address and browser type, to keep the service secure and working.</p>\n        <h2>Who sees your records</h2>\n        <p>Your clinical records are shared with the doctors and staff involved in your care. We do not sell your information.</p>\n        <h2>Changes</h2>\n        <p>We may update this policy. Significant changes will be shown on this website.</p>\n        <h2>Questions</h2>\n        <p><a href="./contact">Contact the clinic</a> if you have a question about your information.</p>\n      </div>\n    </section>')
page('terms.html', 'Terms and conditions | Vijaya Eye Clinic', 'Terms for using the Vijaya Eye Clinic website, booking and online payments.', '', '    <div class="page-head">\n      <div class="wrap">\n        <p class="crumbs"><a href="./">Home</a> / Terms and conditions</p>\n        <h1>Terms and conditions</h1>\n        <p>These terms cover your use of this website, our appointment booking and our online payment services. By using them you agree to these terms.</p>\n      </div>\n    </div>\n    <section class="section">\n      <div class="wrap prose">\n        <h2>Using this website</h2>\n        <p>You confirm that you are at least 18 years old, or are using the site with a parent or guardian.</p>\n        <p>The content, logo and graphics on this website belong to Vijaya Eye Clinic and may not be reproduced without written consent.</p>\n        <p>The information on this website is general and does not replace an examination by an eye doctor.</p>\n        <h2>Appointments and medical services</h2>\n        <p>Please give true, accurate and current information when you book or register.</p>\n        <p>Booking online does not replace an examination in person.</p>\n        <p>In an emergency, come to the hospital or go to the nearest emergency department at once.</p>\n        <h2>Online payments</h2>\n        <p>Card and account details must be correct and lawfully yours, and you confirm you are authorised to use the payment method.</p>\n        <p>We take care to keep payments secure, but sending information over the internet always carries some risk.</p>\n        <p>We do not charge a fee for paying online. Payment gateway charges and taxes, where they apply, are borne by the user.</p>\n        <h2>Liability</h2>\n        <p>Online services are offered as a convenience. We may suspend them at any time.</p>\n        <h2>Law</h2>\n        <p>These terms are governed by the laws of India, and the courts of Bengaluru have jurisdiction.</p>\n      </div>\n    </section>')
page('refund.html', 'Refund policy | Vijaya Eye Clinic', 'Refunds, cancellations and payment problems at Vijaya Eye Clinic.', '', '    <div class="page-head">\n      <div class="wrap">\n        <p class="crumbs"><a href="./">Home</a> / Refund policy</p>\n        <h1>Refund policy</h1>\n        <p>How we handle refunds, cancellations and payment problems.</p>\n      </div>\n    </div>\n    <section class="section">\n      <div class="wrap prose">\n        <h2>Cancellations</h2>\n        <p>A completed payment cannot be cancelled automatically. If you cannot attend an appointment or service you have paid for, contact our administrative team to request a refund.</p>\n        <h2>Duplicate or fraudulent payments</h2>\n        <p>Contact us directly. Our billing team will review the payment and resolve it.</p>\n        <h2>If a payment fails part-way</h2>\n        <ul>\n          <li>If your account was debited, do not pay again. Contact us to confirm the status of the payment.</li>\n          <li>If your account was not debited, you may safely make the payment again.</li>\n        </ul>\n        <h2>Chargebacks</h2>\n        <p>If you dispute a payment, please contact the clinic first. Approved refunds are made through the payment gateway or by another method our management decides.</p>\n        <h2>How long a refund takes</h2>\n        <p>Once a refund is approved, the amount is credited to the original payment method within 7 to 10 working days.</p>\n        <h2>Contact</h2>\n        <p><a href="./contact">Contact the clinic</a> about any payment, refund or cancellation.</p>\n      </div>\n    </section>')

# ------------------------------------------------------------------ branches
def branch_gallery(items):
    return '<ul class="gallery">\n' + '\n'.join(fig(s, c) for s, c in items) + '\n        </ul>'


page('branch-vijayanagar.html', 'Vijayanagar hospital | Vijaya Eye Clinic, Bengaluru',
     'Vijaya Eye Clinic main hospital at PV Plaza, MC Layout, Vijayanagar, Bengaluru: address, timings, phone, directions and facilities.',
     'contact', f'''    <div class="page-head">
      <div class="wrap">
        <p class="crumbs"><a href="./">Home</a> / <a href="./contact">Locations</a> / Vijayanagar</p>
        <p class="kicker">Main hospital</p>
        <h1>Vijayanagar</h1>
        <p>Five minutes from Vijayanagar Metro Station. BMTC buses from Majestic, Market and Rajajinagar stop in front of the clinic.</p>
      </div>
    </div>
    <section class="section">
      <div class="wrap contact-grid">
        <div>
          {CONTACT_FACTS}
        </div>
        {URGENT}
      </div>
    </section>
    <section class="section tint" aria-labelledby="in-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="in-title">Inside the hospital</h2></div>
          <a class="more" href="./doctors">Doctors at Vijaya Eye Clinic</a>
        </div>
        {branch_gallery([('reception', 'Reception'), ('operation-theatre', 'Operation theatre'), ('operating-microscope', 'Operating microscope'), ('diagnostics', 'Diagnostic imaging'), ('laser', 'Laser treatment unit'), ('examination-room', 'Examination room'), ('recovery', 'Recovery room'), ('neha-opticals', 'Neha Opticals, the in-house optical store')])}
      </div>
    </section>
{BAND}''', find=('Vijayanagar hospital', 'Location', 'vijayanagar main hospital address directions timings pv plaza mc layout'))

page('branch-nagadevanahalli.html', 'Nagadevanahalli branch | Vijaya Eye Clinic, Bengaluru',
     'Vijaya Eye Clinic branch hospital on the Outer Ring Road at Bhuvaneshwari Nagar, Nagadevanahalli, Bengaluru: address, phone, directions and services.',
     'contact', f'''    <div class="page-head">
      <div class="wrap">
        <p class="crumbs"><a href="./">Home</a> / <a href="./contact">Locations</a> / Nagadevanahalli</p>
        <p class="kicker">Branch hospital</p>
        <h1>Nagadevanahalli</h1>
        <p>Our second hospital, on the Outer Ring Road at Bhuvaneshwari Nagar, with parking at the door.</p>
      </div>
    </div>
    <section class="section">
      <div class="wrap contact-grid">
        <div>
          <dl class="facts">
            <div class="row"><dt>Address</dt><dd>No. 12/2/B, Outer Ring Road<br>Bhuvaneshwari Nagar, Nagadevanahalli<br>Bengaluru, Karnataka 560060</dd></div>
            <div class="row"><dt>Phone</dt><dd><a href="tel:+917090001581">+91 70900 01581</a></dd></div>
            <div class="row"><dt>Timings</dt><dd>Please call the branch to confirm today's timings.</dd></div>
            <div class="row"><dt>Services</dt><dd>Cataract surgery, computerised eye testing, children's eye care, retina checks for diabetes, urgent eye care, and an optical store.</dd></div>
          </dl>
          <p class="contact-actions"><a class="button" href="tel:+917090001581">{I_PHONE}Call the branch</a> <a class="button outline" href="https://maps.google.com/?q=Vijaya+Eye+Clinic+Nagadevanahalli+Bangalore" rel="noopener">{I_PIN}Get directions</a></p>
        </div>
        {URGENT}
      </div>
    </section>
    <section class="section tint" aria-labelledby="in-title">
      <div class="wrap">
        <div class="section-head">
          <div><span class="rule"></span><h2 id="in-title">Inside the branch</h2></div>
          <a class="more" href="./branch-vijayanagar">The main hospital in Vijayanagar</a>
        </div>
        {branch_gallery([('nagadevanahalli-consulting', 'Consulting room'), ('nagadevanahalli-examination', 'Examination room'), ('nagadevanahalli-optical-store', 'Optical store')])}
      </div>
    </section>
{BAND}''', find=('Nagadevanahalli branch', 'Location', 'nagadevanahalli branch outer ring road bhuvaneshwari nagar address directions'))

# ------------------------------------------------------------------ site search
SEARCH_INDEX += [
    {'t': 'Your visit', 'k': 'Patients', 'u': './patients', 'w': 'visit what to bring surgery day registration consultation'},
    {'t': 'Cashless Mediclaim and insurance', 'k': 'Patients', 'u': './patients#insurance', 'w': 'insurance cashless mediclaim tpa kass ' + ' '.join(INSURERS).lower()},
    {'t': 'Questions people ask', 'k': 'Patients', 'u': './patients#faq', 'w': 'faq questions appointment children lasik day care'},
    {'t': 'Contact and directions', 'k': 'Page', 'u': './contact', 'w': 'contact phone whatsapp address map directions timings hours email'},
    {'t': 'Eye emergency', 'k': 'Urgent', 'u': './contact#emergency', 'w': 'emergency urgent sudden loss of vision injury chemical pain red eye flashes floaters'},
    {'t': 'About Vijaya Eye Clinic', 'k': 'Page', 'u': './about', 'w': 'about history founder vision mission values iso certificate careers community'},
    {'t': 'Neha Opticals', 'k': 'Page', 'u': './opticals', 'w': 'opticals spectacles glasses frames lenses optical store'},
    {'t': 'International patients', 'k': 'Page', 'u': './international', 'w': 'international patients abroad travel'},
    {'t': 'Technology and facilities', 'k': 'Page', 'u': './specialities#technology', 'w': 'technology equipment oct laser theatre ' + ' '.join(n for n, _ in FACILITIES).lower()},
]
open('assets/search-index.js', 'w').write('// Written by frontend/scripts/build_website.py. Do not edit by hand.\nwindow.SEARCH = ' + json.dumps(SEARCH_INDEX, ensure_ascii=False, indent=0) + ';\n')

page('404.html', 'Page not found | Vijaya Eye Clinic', 'This page does not exist.', '', '''    <div class="page-head">
      <div class="wrap">
        <h1>This page does not exist</h1>
        <p>The link may be out of date. Go to the <a href="./">home page</a>, or use the menu.</p>
      </div>
    </div>''')
