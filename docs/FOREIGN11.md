# Shabakeh 7

The [official weekly schedule](https://www.shabakeh7.com/schedule) uses Tehran time and [numeric weekday grids](https://shabakeh7.com/api/schedule?day=2) with Saturday as zero. Each build checks yesterday through the day after tomorrow for overnight boundaries. The collector uses explicit times only, discards overlapping slots and keeps at most the coming 48 hours of starts. This is the broadcaster's recurring schedule. Exceptions to the weekly schedule may affect actual broadcasts.

Run python -B tools/test_foreign11.py for offline checks.
