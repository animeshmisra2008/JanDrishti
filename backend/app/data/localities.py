"""Bundled locality lookup used for deterministic search/reverse lookups.

No external paid geocoding service is required for local development. The
table below covers the Bengaluru demo area; extend it or swap in a provider
adapter behind the same service interface.
"""

from __future__ import annotations

from typing import TypedDict


class Locality(TypedDict):
    locality: str
    ward: str
    latitude: float
    longitude: float
    aliases: list[str]


LOCALITIES: list[Locality] = [
    {"locality": "Indiranagar", "ward": "Ward 80", "latitude": 12.9784, "longitude": 77.6408, "aliases": ["indira nagar", "100 feet road", "12th main"]},
    {"locality": "Domlur", "ward": "Ward 80", "latitude": 12.9609, "longitude": 77.6387, "aliases": ["domlur layout", "embassy golf links"]},
    {"locality": "Koramangala", "ward": "Ward 151", "latitude": 12.9352, "longitude": 77.6245, "aliases": ["koramangala 4th block", "sony world"]},
    {"locality": "HSR Layout", "ward": "Ward 174", "latitude": 12.9116, "longitude": 77.6389, "aliases": ["hsr", "sector 2 hsr"]},
    {"locality": "Jayanagar", "ward": "Ward 168", "latitude": 12.9308, "longitude": 77.5838, "aliases": ["jaya nagar", "4th block jayanagar"]},
    {"locality": "Malleshwaram", "ward": "Ward 64", "latitude": 13.0055, "longitude": 77.5691, "aliases": ["malleswaram", "mantri mall"]},
    {"locality": "Whitefield", "ward": "Ward 84", "latitude": 12.9698, "longitude": 77.7500, "aliases": ["white field", "itpl"]},
    {"locality": "MG Road", "ward": "Ward 110", "latitude": 12.9756, "longitude": 77.6066, "aliases": ["mahatma gandhi road", "trinity circle"]},
    {"locality": "Hebbal", "ward": "Ward 17", "latitude": 13.0358, "longitude": 77.5970, "aliases": ["hebbal flyover", "manyata tech park"]},
    {"locality": "Rajajinagar", "ward": "Ward 100", "latitude": 12.9915, "longitude": 77.5550, "aliases": ["rajaji nagar", "navrang"]},
    {"locality": "Bellandur", "ward": "Ward 150", "latitude": 12.9260, "longitude": 77.6762, "aliases": ["bellandur gate", "ecospace"]},
    {"locality": "Marathahalli", "ward": "Ward 85", "latitude": 12.9591, "longitude": 77.6974, "aliases": ["maratha halli", "kalamandir"]},
]
