-- company_settings.logo_object_key was schema-only (never written to) since Phase 1 and assumed
-- an external object store that was never built. Rather than stand up S3/local-disk storage
-- infrastructure before it's needed, the logo is stored directly as a base64 data URI - small
-- enough for a single company logo, and avoids a cloud-storage dependency this environment
-- doesn't have (see docs/IMPLEMENTATION_PLAN.md "Central Cloud Database" - still blocked).
ALTER TABLE company_settings RENAME COLUMN logo_object_key TO logo_data_uri;
ALTER TABLE company_settings ALTER COLUMN logo_data_uri TYPE TEXT;
