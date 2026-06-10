# Modernization Plan for report-20260610125927

## Summary
This plan scopes the selected assessment categories for the `resident-portal` Java application. It focuses on credentials hardening, secure cryptography, environment readiness, containerization, and Azure deployment readiness while also covering formal CWE and CVE remediation tasks.

## Selected Categories
- Local Credential: Migrate from Plaintext Credentials to Azure Key Vault
- Spring Migration (Spring Cloud): Deploy Spring Cloud App To Azure
- Insecure Random: Use Cryptographically Secure Random Number Generation
- Hardcoded Credential: Remove Hardcoded Credentials
- Remote Communication (Hardcoded Urls): Check hardcoded URLs
- Containerization: Containerize Java Application for Container Readiness
- Weak Cryptography: Replace Weak Cryptographic Algorithms
- Java Version Upgrade: Upgrade Java Version
- Scan and resolve CWE-259 vulnerabilities
- Scan and resolve CWE-798 vulnerabilities
- Scan and fix CVE vulnerabilities

## Scope and Priorities
1. Validate and upgrade Java runtime alignment to the latest LTS.
2. Remove hardcoded credentials and plaintext secrets.
3. Migrate secret handling to Azure Key Vault.
4. Replace insecure random number generation and weak cryptographic algorithms.
5. Eliminate hardcoded URLs and make remote endpoints configurable.
6. Add containerization support with a Dockerfile for container readiness.
7. Deploy the application to Azure Spring Cloud / Azure Spring Apps.
8. Perform CWE-259, CWE-798, and CVE remediation as explicit security validation tasks.

## Task Dependencies
- `Upgrade Java Version` is a foundational task and should be validated before containerization or cloud deployment.
- `Remove Hardcoded Credentials` must complete before `Migrate secrets to Azure Key Vault`.
- `Replace insecure RNG` and `Replace weak cryptography` should be completed before final deployment verification.
- `Containerize Java Application` depends on prior build and security fixes.
- `Deploy Spring Cloud App To Azure` depends on container readiness and secure secret handling.

## Tasks
1. Upgrade Java Version to latest LTS and verify build/runtime alignment.
2. Remove hardcoded credentials from source and configuration.
3. Migrate plaintext credentials and secrets to Azure Key Vault.
4. Use cryptographically secure random number generation.
5. Replace weak SHA-1 cryptographic algorithms.
6. Identify and refactor hardcoded HTTP URLs.
7. Containerize the Java application for container readiness.
8. Deploy the Spring Cloud application to Azure.
9. Scan and resolve CWE-259 vulnerabilities.
10. Scan and resolve CWE-798 vulnerabilities.
11. Scan and fix CVE vulnerabilities.

## Notes
- The plan is based on the selected report categories and the report identifier `report-20260610125927`.
- If any task requires exact Azure subscription or Spring Cloud service configuration, capture those details before execution.
- This plan is intentionally limited to planning output only; no execution is performed here.
