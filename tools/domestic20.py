"""Read the official Persian iFilm schedule through its language-specific host."""
from datetime import datetime, timedelta
import logging

from domestic10 import FILM, TEHRAN, film_day, film_rows, read


PERSIAN = FILM.replace("www.ifilmtv.ir", "fa.ifilmtv.ir")


def collect(now):
    today = datetime.fromtimestamp(now, TEHRAN).date()
    days = []
    for day in (today, today + timedelta(days=1)):
        try:
            # The site sometimes returns today's response for tomorrow's URL.
            # Require the embedded epoch, Tehran clock and UTC clock to agree.
            schedule = film_day(read(PERSIAN.format(day)), day)
            if list(schedule) != sorted(schedule):
                raise ValueError("unordered schedule")
            days.append(schedule)
        except (OSError, ValueError, TypeError, KeyError, AttributeError, OverflowError) as exc:
            logging.warning("Persian iFilm %s skipped (%s)", day, type(exc).__name__)
    for row in film_rows(days, now):
        title = row[3]
        if (len(title) <= 160 and any(c.isalpha() for c in title)
                and "://" not in title and title not in {"پخش زنده", "نامشخص", "بدون عنوان"}):
            yield row
