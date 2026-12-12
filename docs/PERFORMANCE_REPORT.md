# Packaged application performance

Measured on 2026-12-12. These loopback results describe the local workload. Estimate production capacity with staged measurements.

The fixture contains 10 trips across two currencies, 12 activities and 1 committed actual expense on the measured trip. The settlement sample reads the owner-only balance view. Collaborative settlement correctness is covered by the group fixture and MySQL suite.

Packaged Java process ready in 33.92 seconds. Hardware: Intel(R) Core(TM) i3-1005G1 CPU @ 1.20GHz, 4 logical CPUs, 7.8 GiB RAM. The JVM was limited to a 512 MiB heap and two active processors. Disposable MySQL 8.4.13 and the HTTP client shared the workstation.

Each endpoint had one warm-up. Latency is end-to-end HTTP time with complete response body consumption. Login includes retrieving the CSRF form. The measured sequence took 33.97 seconds. No external map, weather or model service was contacted.

| Operation | Samples | Concurrency | p50 ms | p95 ms | Requests/s | Errors |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Landing | 12 | 2 | 34.9 | 769.3 | 12.44 | 0 |
| Login | 6 | 1 | 688.7 | 3265.4 | 0.8 | 0 |
| Dashboard | 12 | 2 | 111.7 | 138.4 | 16.55 | 0 |
| Trip overview | 12 | 2 | 108.5 | 200.6 | 14.27 | 0 |
| Itinerary | 12 | 2 | 143.4 | 355.4 | 10.75 | 0 |
| Budget | 12 | 2 | 77.9 | 119.2 | 21.98 | 0 |
| Analytics | 12 | 2 | 126.9 | 331.1 | 9.72 | 0 |
| PDF generation | 12 | 2 | 378.7 | 1001.6 | 3.91 | 0 |
| Intelligence | 12 | 2 | 53.4 | 81.2 | 33.33 | 0 |
| Settlement overview | 12 | 2 | 52.2 | 127.7 | 22.91 | 0 |
| Offline replay | 12 | 2 | 44.9 | 114.8 | 28.87 | 0 |

The process working set was 128.4 MiB before and 472.5 MiB after the sample. These are point readings. GC pauses and database pool utilization require separate sampling. Hosted RAM and throughput still require a staged test.

## Query-plan review

Checks against a newly migrated disposable schema show indexed access for owner trip lookup, itinerary day filtering and actual-expense aggregation. MySQL selected ix_trip_owner_start, ix_activity_day_order and ix_expense_totals, respectively. The sparse unread-notice plan used uq_notification_event with filesort. The composite primary key supports receipt point lookups. A scan on a tiny schema yields no basis for adding speculative indexes. The app uses a five-connection maximum with zero minimum idle by default. Recheck sizes and plans on a realistic staging dataset.
