# 0.4.0 work in progress

Paused at the user's request. Last verified preview is 0.3.0 at 805cd65. No release from this checkpoint. All edits are confined to Kashi Live.

Drafts include direct regional EPG, guide search and timeline, current and upcoming programmes on the grid, in-app reminders, logo alternatives and bounded cache, and a build-time optional HTTPS mirror client. See AUTO-GUIDE.md, LOGOS.md and TIMELINE.md.

Resume by inspecting the local work/v4build.log outside this repository and rerunning testDebugUnitTest and assemblePreview. Check Kotlin integration, D-pad focus, reminders and timeline navigation, resource usage, stale and interrupted refreshes, download privacy and settings. Verify guide freshness on the target network. Add tests for StaticData, Reminders and connected UI, then render and inspect the screens. Finish the offline generator and opt-in GitHub Actions workflow for manifest.json, channels.db.gz, logos.tsv.gz and regional epg files. The mirror is disabled by default. No remote is configured. Review publishing rights before distributing any data. Update the English plan and verification records before signing and packaging. Leave the launcher unchanged.
