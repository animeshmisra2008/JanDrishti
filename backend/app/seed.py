"""Idempotent demo seed for JanDrishti.

Creates fictional demo users, reports (with illustrative photos), timeline
events, supports, and public toilets around Indiranagar, Bengaluru.

Usage:
    python -m app.seed

All photos under app/static/seed are generated illustrations, not real photos.
"""

from __future__ import annotations

import io
import math
import random
import sys
from datetime import timedelta
from hashlib import sha256
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

from app.core.config import settings
from app.core.database import SessionLocal, engine
from app.core.security import utcnow
from app.models import (
    Base,
    PublicToilet,
    Report,
    ReportMedia,
    ReportStatusEvent,
    ReportSupport,
    ReportVerification,
    User,
)
from app.storage import get_storage

SEED_DIR = Path(__file__).parent / "static" / "seed"
IMAGE_SIZE = (800, 600)


def _font(size: int):
    try:
        return ImageFont.load_default(size=size)
    except Exception:
        return ImageFont.load_default()


def _scene(name: str, title: str, subtitle: str, accent: tuple[int, int, int]) -> Image.Image:
    width, height = IMAGE_SIZE
    image = Image.new("RGB", IMAGE_SIZE, (210, 224, 242))
    draw = ImageDraw.Draw(image)
    for y in range(height):
        ratio = y / height
        color = (
            int(197 + (245 - 197) * ratio),
            int(214 + (248 - 214) * ratio),
            int(236 + (253 - 236) * ratio),
        )
        draw.line([(0, y), (width, y)], fill=color)
    horizon = int(height * 0.58)
    draw.rectangle([(0, horizon), (width, height)], fill=(74, 82, 96))
    draw.line([(0, horizon + 40), (width, horizon + 40)], fill=(236, 238, 244), width=8)
    random.seed(name)
    if name.startswith("toilet"):
        draw.rounded_rectangle([(190, 150), (610, horizon + 10)], radius=18, fill=accent)
        draw.rectangle([(160, 120), (640, 165)], fill=(15, 46, 92))
        draw.rounded_rectangle([(350, 300), (450, horizon + 10)], radius=8, fill=(240, 244, 250))
        draw.rounded_rectangle([(245, 250), (315, 310)], radius=8, fill=(255, 255, 255))
        draw.rounded_rectangle([(485, 250), (555, 310)], radius=8, fill=(255, 255, 255))
        draw.text((245, 355), "WC", fill=(15, 46, 92), font=_font(30))
        draw.rectangle([(0, horizon + 60), (width, height)], fill=(96, 104, 118))
    elif name == "report_road_damage":
        for cx, cy, rx, ry in [(400, 470, 140, 55), (250, 520, 60, 22), (560, 510, 48, 18)]:
            draw.ellipse([(cx - rx, cy - ry), (cx + rx, cy + ry)], fill=(38, 42, 50))
        draw.line([(300, 430), (345, 470), (390, 445)], fill=(30, 33, 40), width=6)
    elif name == "report_blocked_drain":
        draw.rectangle([(210, 440), (590, 520)], fill=(44, 48, 56), outline=(190, 198, 210), width=4)
        for x in range(230, 580, 34):
            draw.line([(x, 448), (x, 512)], fill=(120, 128, 140), width=5)
        for i in range(8):
            cx = 240 + i * 46
            draw.ellipse([(cx - 30, 478), (cx + 34, 512)], fill=accent, outline=(210, 230, 250))
        for i in range(10):
            cx = random.randint(180, 620)
            cy = random.randint(395, 430)
            r = random.randint(8, 20)
            draw.ellipse([(cx - r, cy - r), (cx + r, cy + r)], fill=(122, 92, 62))
    else:  # overflowing bin / dumping / resolved
        draw.rounded_rectangle([(300, 280), (500, 470)], radius=16, fill=accent)
        draw.rounded_rectangle([(280, 250), (520, 295)], radius=12, fill=(20, 74, 52))
        draw.text((340, 350), "USE ME", fill=(255, 255, 255), font=_font(26))
        if "after" not in name:
            colors = [(224, 96, 56), (238, 178, 60), (70, 130, 180), (110, 170, 120), (230, 230, 235)]
            for _ in range(34):
                cx = random.randint(170, 630)
                cy = random.randint(330, 560)
                r = random.randint(10, 26)
                draw.ellipse([(cx - r, cy - r), (cx + r, cy + r)], fill=random.choice(colors))
            draw.rounded_rectangle([(120, 480), (235, 580)], radius=14, fill=(215, 222, 232))
            draw.rounded_rectangle([(560, 460), (675, 585)], radius=14, fill=(218, 188, 120))
        else:
            draw.line([(140, 520), (660, 520)], fill=(96, 150, 112), width=10)
            draw.ellipse([(580, 200), (700, 320)], fill=(34, 150, 100))
            draw.line([(606, 262), (634, 290), (682, 232)], fill=(255, 255, 255), width=14)

    overlay = Image.new("RGBA", IMAGE_SIZE, (0, 0, 0, 0))
    odraw = ImageDraw.Draw(overlay)
    odraw.rounded_rectangle([(28, 26), (772, 130)], radius=22, fill=(11, 31, 64, 190))
    odraw.text((52, 44), title, fill=(255, 255, 255, 255), font=_font(34))
    odraw.text((54, 90), subtitle, fill=(214, 228, 248, 255), font=_font(20))
    image = Image.alpha_composite(image.convert("RGBA"), overlay).convert("RGB")
    return image


SEED_IMAGES: list[tuple[str, str, str, tuple[int, int, int]]] = [
    ("report_overflowing_bin.jpg", "Overflowing bin", "Indiranagar demo photo", (34, 120, 84)),
    ("report_blocked_drain.jpg", "Blocked drain", "Indiranagar demo photo", (54, 120, 190)),
    ("report_illegal_dumping.jpg", "Waste dumping", "Indiranagar demo photo", (150, 96, 140)),
    ("report_road_damage.jpg", "Road damage", "Indiranagar demo photo", (120, 130, 150)),
    ("report_resolved_before.jpg", "Before cleanup", "Citizen report photo", (34, 120, 84)),
    ("report_resolved_after.jpg", "After cleanup", "Operator resolution photo", (34, 150, 100)),
    ("toilet_metro.jpg", "Metro Sulabh", "Public toilet", (40, 96, 170)),
    ("toilet_busstand.jpg", "Bus stand facility", "Public toilet", (46, 110, 150)),
    ("toilet_market.jpg", "Market toilet", "Public toilet", (80, 110, 150)),
    ("toilet_park.jpg", "Park washroom", "Public toilet", (60, 130, 120)),
    ("toilet_domlur.jpg", "Domlur depot", "Public toilet", (70, 100, 160)),
]


def generate_seed_images(directory: Path = SEED_DIR) -> None:
    directory.mkdir(parents=True, exist_ok=True)
    for filename, title, subtitle, accent in SEED_IMAGES:
        target = directory / filename
        if target.exists():
            continue
        image = _scene(filename.removesuffix(".jpg"), title, subtitle, accent)
        image.save(target, format="JPEG", quality=86)


def _stored_media(
    session, *, report: Report, uploader: User, filename: str, kind: str, created_at
) -> ReportMedia:
    source = SEED_DIR / filename
    data = source.read_bytes()
    key = f"seed/{filename}"
    get_storage().save(key, data, "image/jpeg")
    row = ReportMedia(
        report_id=report.id,
        uploader_id=uploader.id,
        kind=kind,
        storage_key=key,
        mime_type="image/jpeg",
        size_bytes=len(data),
        width=IMAGE_SIZE[0],
        height=IMAGE_SIZE[1],
        sha256=sha256(data).hexdigest(),
        created_at=created_at,
    )
    session.add(row)
    return row


def seed() -> None:
    generate_seed_images()
    if engine.dialect.name == "sqlite":
        Base.metadata.create_all(bind=engine)
    session = SessionLocal()
    now = utcnow()
    try:
        def get_or_create_user(phone: str, **kwargs) -> User:
            user = session.query(User).filter(User.phone == phone).one_or_none()
            if user is None:
                user = User(phone=phone, **kwargs)
                session.add(user)
                session.flush()
            return user

        operator = get_or_create_user(
            "+919000000001",
            display_name="Ward 80 Sanitation Cell",
            role="operator",
            home_ward="Ward 80",
        )
        ananya = get_or_create_user(
            "+919876543210",
            display_name="Ananya Kulkarni",
            role="citizen",
            home_ward="Ward 80",
        )
        rohan = get_or_create_user(
            "+919811112222",
            display_name="Rohan Mehta",
            role="citizen",
            home_ward="Ward 80",
        )
        priya = get_or_create_user(
            "+919822223333",
            display_name="Priya Nair",
            role="citizen",
            home_ward="Ward 80",
        )
        imran = get_or_create_user(
            "+919833334444",
            display_name="Imran Shaikh",
            role="citizen",
            home_ward="Ward 80",
        )
        session.commit()

        def existing_report(code: str) -> Report | None:
            return session.query(Report).filter(Report.tracking_code == code).one_or_none()

        def make_report(
            code: str,
            reporter: User,
            *,
            category: str,
            title: str,
            description: str,
            landmark: str,
            address_text: str,
            lat: float,
            lng: float,
            status: str,
            created_at,
            image: str,
            resolution_image: str | None = None,
            resolution_note: str | None = None,
            assigned_team: str | None = None,
            supporters: list[User] | None = None,
            events: list[tuple[str | None, str, str, str | None, object]] | None = None,
            verified: bool = False,
        ) -> Report | None:
            if existing_report(code) is not None:
                return None
            report = Report(
                tracking_code=code,
                reporter_id=reporter.id,
                category=category,
                title=title,
                description=description,
                landmark=landmark,
                address_text=address_text,
                ward="Ward 80",
                latitude=lat,
                longitude=lng,
                status=status,
                assigned_team=assigned_team,
                resolution_note=resolution_note,
                support_count=0,
                created_at=created_at,
                updated_at=created_at,
            )
            session.add(report)
            session.flush()
            _stored_media(session, report=report, uploader=reporter, filename=image, kind="issue", created_at=created_at)
            if resolution_image:
                _stored_media(
                    session,
                    report=report,
                    uploader=operator,
                    filename=resolution_image,
                    kind="resolution",
                    created_at=created_at + timedelta(hours=3),
                )
                report.resolved_at = created_at + timedelta(hours=3)
            if verified:
                report.verified_at = created_at + timedelta(hours=4)
            for supp in supporters or []:
                existing = session.query(ReportSupport).filter_by(report_id=report.id, user_id=supp.id).one_or_none()
                if existing is None:
                    session.add(ReportSupport(report_id=report.id, user_id=supp.id, created_at=created_at + timedelta(minutes=20)))
            report.support_count = len(supporters or [])
            for from_status, to_status, role, note, when in events or []:
                actor = reporter if role == "citizen" else (operator if role == "operator" else None)
                session.add(
                    ReportStatusEvent(
                        report_id=report.id,
                        from_status=from_status,
                        to_status=to_status,
                        actor_id=actor.id if actor else None,
                        actor_role=role,
                        note=note,
                        created_at=when,
                    )
                )
            return report

        r1 = make_report(
            "JD-DEMO01",
            ananya,
            category="overflowing_bin",
            title="Overflowing garbage bin near Metro Gate 2",
            description="Green municipal bin is full and waste has spilled onto the pedestrian footpath. Passing vehicles are spreading it further.",
            landmark="Near Metro Gate 2",
            address_text="12th Main Rd, Indiranagar",
            lat=12.9789,
            lng=77.6415,
            status="in_review",
            created_at=now - timedelta(hours=2),
            image="report_overflowing_bin.jpg",
            supporters=[rohan, priya, imran],
            events=[
                (None, "submitted", "citizen", "Report submitted with photo and location.", now - timedelta(hours=2)),
                ("submitted", "in_review", "operator", "Received by Ward 80 sanitation desk and under review.", now - timedelta(hours=1, minutes=35)),
            ],
        )
        make_report(
            "JD-DEMO02",
            rohan,
            category="blocked_drain",
            title="Blocked storm drain on CMH Road",
            description="The storm drain grate is clogged with leaves and plastic. Water is pooling on the road after light rain.",
            landmark="CMH Road Cross",
            address_text="CMH Road, Indiranagar",
            lat=12.9772,
            lng=77.6390,
            status="submitted",
            created_at=now - timedelta(hours=5),
            image="report_blocked_drain.jpg",
            supporters=[ananya, priya],
            events=[
                (None, "submitted", "citizen", "Report submitted with photo and location.", now - timedelta(hours=5)),
            ],
        )
        make_report(
            "JD-DEMO03",
            priya,
            category="illegal_dumping",
            title="Illegal waste dumping behind HAL 2nd Stage park",
            description="Construction debris and household waste dumped along the boundary wall overnight.",
            landmark="Behind HAL 2nd Stage Park",
            address_text="HAL 2nd Stage, Indiranagar",
            lat=12.9688,
            lng=77.6448,
            status="assigned",
            created_at=now - timedelta(days=1, hours=2),
            image="report_illegal_dumping.jpg",
            assigned_team="Ward 80 Sanitation Team",
            supporters=[ananya],
            events=[
                (None, "submitted", "citizen", "Report submitted with photo and location.", now - timedelta(days=1, hours=2)),
                ("submitted", "in_review", "operator", "Received by Ward 80 sanitation desk.", now - timedelta(days=1)),
                ("in_review", "assigned", "operator", "Assigned to Ward 80 Sanitation Team.", now - timedelta(hours=20)),
            ],
        )
        make_report(
            "JD-DEMO04",
            rohan,
            category="road_damage",
            title="Deep pothole at 12th Main junction",
            description="Pothole has widened after rain and two-wheelers swerve into the oncoming lane to avoid it.",
            landmark="12th Main Junction",
            address_text="12th Main Rd, Indiranagar",
            lat=12.9801,
            lng=77.6422,
            status="in_progress",
            created_at=now - timedelta(days=2),
            image="report_road_damage.jpg",
            assigned_team="Ward 80 Road Works",
            events=[
                (None, "submitted", "citizen", "Report submitted with photo and location.", now - timedelta(days=2)),
                ("submitted", "in_review", "operator", "Verified location with ward engineer.", now - timedelta(days=1, hours=22)),
                ("in_review", "assigned", "operator", "Assigned to Ward 80 Road Works.", now - timedelta(days=1, hours=18)),
                ("assigned", "in_progress", "operator", "Cold-mix patching scheduled for this afternoon.", now - timedelta(hours=6)),
            ],
        )
        r5 = make_report(
            "JD-DEMO05",
            ananya,
            category="overflowing_bin",
            title="Overflowing garbage bin near school gate",
            description="Bin outside the school gate overflows every morning. Waste blocks the footpath used by children.",
            landmark="Near Government School Gate",
            address_text="10th Main Rd, Indiranagar",
            lat=12.9755,
            lng=77.6432,
            status="resolved",
            created_at=now - timedelta(days=1, hours=6),
            image="report_resolved_before.jpg",
            resolution_image="report_resolved_after.jpg",
            resolution_note="Garbage cleared and the area was disinfected. Please review the after photo.",
            assigned_team="Ward 80 Sanitation Team",
            supporters=[priya, imran],
            events=[
                (None, "submitted", "citizen", "Report submitted with photo and location.", now - timedelta(days=1, hours=6)),
                ("submitted", "in_review", "operator", "Received by Ward 80 sanitation desk.", now - timedelta(days=1, hours=4)),
                ("in_review", "assigned", "operator", "Assigned to Ward 80 Sanitation Team.", now - timedelta(days=1, hours=3)),
                ("assigned", "in_progress", "operator", "Clean-up crew dispatched.", now - timedelta(hours=4)),
                ("in_progress", "resolved", "operator", "Garbage cleared and the area was disinfected. Please review the after photo.", now - timedelta(hours=2)),
            ],
        )
        r6 = make_report(
            "JD-DEMO06",
            priya,
            category="overflowing_bin",
            title="Garbage dump at 100 Feet Road cleared",
            description="Household waste was dumped at the corner shop entrance and blocked customers.",
            landmark="Opposite 100 Feet Road Park",
            address_text="100 Feet Road, Indiranagar",
            lat=12.9797,
            lng=77.6436,
            status="verified",
            created_at=now - timedelta(days=3),
            image="report_resolved_before.jpg",
            resolution_image="report_resolved_after.jpg",
            resolution_note="Waste removed and corner swept. Citizen confirmed the fix.",
            assigned_team="Ward 80 Sanitation Team",
            supporters=[rohan],
            verified=True,
            events=[
                (None, "submitted", "citizen", "Report submitted with photo and location.", now - timedelta(days=3)),
                ("submitted", "in_review", "operator", "Received by Ward 80 sanitation desk.", now - timedelta(days=3) + timedelta(hours=1)),
                ("in_review", "assigned", "operator", "Assigned to Ward 80 Sanitation Team.", now - timedelta(days=3) + timedelta(hours=2)),
                ("assigned", "in_progress", "operator", "Clean-up crew dispatched.", now - timedelta(days=3) + timedelta(hours=3)),
                ("in_progress", "resolved", "operator", "Waste removed and corner swept.", now - timedelta(days=3) + timedelta(hours=4)),
                ("resolved", "verified", "citizen", "Citizen accepted the resolution.", now - timedelta(days=3) + timedelta(hours=5)),
            ],
        )
        if r6 is not None:
            session.add(
                ReportVerification(
                    report_id=r6.id,
                    reporter_id=priya.id,
                    decision="accepted",
                    note=None,
                    created_at=now - timedelta(days=3) + timedelta(hours=5),
                )
            )

        if session.query(PublicToilet).count() == 0:
            toilets = [
                PublicToilet(
                    name="Indiranagar Metro Sulabh Complex",
                    address="CMH Road, Indiranagar",
                    ward="Ward 80",
                    latitude=12.9789,
                    longitude=77.6412,
                    category="public",
                    is_free=True,
                    is_accessible=True,
                    has_women_section=True,
                    open_hours="5:30 AM – 10:30 PM",
                    amenities=["Running water", "Wheelchair ramp", "Women's section"],
                    image_url="/static/seed/toilet_metro.jpg",
                ),
                PublicToilet(
                    name="BMTC Bus Stand Public Facility",
                    address="100 Feet Road, Indiranagar",
                    ward="Ward 80",
                    latitude=12.9781,
                    longitude=77.6429,
                    category="public",
                    is_free=True,
                    is_accessible=False,
                    has_women_section=True,
                    open_hours="Open 24 hrs",
                    amenities=["Soap & water", "Attendant on duty"],
                    image_url="/static/seed/toilet_busstand.jpg",
                ),
                PublicToilet(
                    name="Indiranagar Market Community Toilet",
                    address="12th Main Market, Indiranagar",
                    ward="Ward 80",
                    latitude=12.9769,
                    longitude=77.6402,
                    category="community",
                    is_free=False,
                    is_accessible=False,
                    has_women_section=True,
                    open_hours="6:00 AM – 9:00 PM",
                    amenities=["Attendant on duty", "Paid (₹5)"],
                    image_url="/static/seed/toilet_market.jpg",
                ),
                PublicToilet(
                    name="100 Feet Road Park Accessible Washroom",
                    address="100 Feet Road Park, Indiranagar",
                    ward="Ward 80",
                    latitude=12.9797,
                    longitude=77.6436,
                    category="accessible",
                    is_free=True,
                    is_accessible=True,
                    has_women_section=False,
                    open_hours="6:00 AM – 8:00 PM",
                    amenities=["Wheelchair ramp", "Running water"],
                    image_url="/static/seed/toilet_park.jpg",
                ),
                PublicToilet(
                    name="Domlur Bus Depot Public Toilet",
                    address="Domlur Bus Depot, Domlur",
                    ward="Ward 80",
                    latitude=12.9612,
                    longitude=77.6382,
                    category="public",
                    is_free=True,
                    is_accessible=False,
                    has_women_section=True,
                    open_hours="5:00 AM – 11:00 PM",
                    amenities=["Running water", "Women's section"],
                    image_url="/static/seed/toilet_domlur.jpg",
                ),
            ]
            session.add_all(toilets)

        session.commit()
        print("Seed complete.")
        print("  Operator : +91 90000 00001  (dev OTP 123456)")
        print("  Citizen  : +91 98765 43210  (Ananya Kulkarni — demo reporter)")
        print("  Reports  : 6 demo reports (one awaiting citizen verification: JD-DEMO05)")
        print("  Toilets  : 5 demo public toilets")
    except Exception:
        session.rollback()
        raise
    finally:
        session.close()


if __name__ == "__main__":
    if "--assets-only" in sys.argv:
        generate_seed_images()
        print(f"Generated seed images in {SEED_DIR}")
    else:
        seed()
