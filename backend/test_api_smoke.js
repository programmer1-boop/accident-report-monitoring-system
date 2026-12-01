/**
 * ARMS Backend API Smoke & Integration Test Script
 * Aligned strictly with system_architecture_requirements_document-2.md
 * Run while `npm start` is active:
 *   node test_api_smoke.js
 */
const BASE_URL = process.env.ARMS_BASE_URL || 'http://localhost:5000/api';

async function request(method, path, body = null, token = null) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers['Authorization'] = `Bearer ${token}`;
  const res = await fetch(`${BASE_URL}${path}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
  });
  const data = await res.json().catch(() => ({}));
  return { status: res.status, data };
}

async function run() {
  console.log(`[ARMS Smoke Test] Testing ${BASE_URL}...`);

  const health = await request('GET', '/health');
  console.log('1. GET /health ->', health.status, health.data.database || health.data);

  const citLogin = await request('POST', '/auth/login', {
    email: 'citizen@arms.gov.ph',
    password: 'password123',
  });
  console.log('2. POST /auth/login (CITIZEN) ->', citLogin.status);

  let reportId = null;
  if (citLogin.status === 200 && citLogin.data.token) {
    const submit = await request('POST', '/reports', {
      incident_type: 'ROAD_ACCIDENT',
      landmark_address: 'Sayre Highway, Poblacion, Valencia City, Bukidnon',
      barangay: 'Poblacion',
      description: 'Automated smoke test road accident report',
      latitude: 7.9064,
      longitude: 125.0942,
      number_of_vehicles: 2,
      number_of_people: 3,
      number_of_injured: 1,
      selected_responders: ['PNP', 'RED_CROSS'],
    }, citLogin.data.token);
    reportId = submit.data.report_id || submit.data.incident_reference;
    console.log('3. POST /reports (CITIZEN) ->', submit.status, reportId || submit.data.error);

    const mine = await request('GET', '/reports/mine', null, citLogin.data.token);
    console.log('4. GET /reports/mine (CITIZEN) ->', mine.status, 'total:', mine.data.total);
  }

  const adminLogin = await request('POST', '/auth/responder/login', {
    email: 'admin@arms.gov.ph',
    password: 'password123',
  });
  console.log('5. POST /auth/responder/login (SUPER_ADMIN) ->', adminLogin.status);

  if (adminLogin.status === 200 && adminLogin.data.token) {
    if (reportId) {
      const verify = await request('PATCH', `/reports/${reportId}/verify`, {
        verified: true,
        reason: 'Verified during automated smoke test',
      }, adminLogin.data.token);
      console.log('6. PATCH /reports/:id/verify ->', verify.status, verify.data.status);

      const dispatch = await request('POST', `/reports/${reportId}/dispatch`, {
        agencies: ['PNP', 'RED_CROSS'],
      }, adminLogin.data.token);
      console.log('7. POST /reports/:id/dispatch ->', dispatch.status, dispatch.data.status);
    }

    const incidents = await request('GET', '/admin/incidents', null, adminLogin.data.token);
    console.log('8. GET /admin/incidents ->', incidents.status, 'total:', incidents.data.total);

    const logs = await request('GET', '/audit-logs?limit=5', null, adminLogin.data.token);
    console.log('9. GET /audit-logs ->', logs.status);
  }

  const pnpLogin = await request('POST', '/auth/responder/login', {
    email: 'pnp@arms.gov.ph',
    password: 'password123',
  });
  console.log(
    '10. POST /auth/responder/login (PNP HEAD) ->',
    pnpLogin.status,
    'rank:',
    pnpLogin.data.user?.responder_rank,
    'isHead:',
    pnpLogin.data.user?.is_agency_head
  );
  if (pnpLogin.data.user?.responder_rank !== 'HEAD' || !pnpLogin.data.user?.is_agency_head) {
    throw new Error('Expected pnp@arms.gov.ph to authenticate as HEAD');
  }

  if (pnpLogin.status === 200 && pnpLogin.data.token) {
    const membersBefore = await request('GET', '/responder/members', null, pnpLogin.data.token);
    console.log('11. GET /responder/members (PNP HEAD) ->', membersBefore.status, 'count:', membersBefore.data.total);

    const uniqueEmail = `pnp.field.${Date.now()}@arms.gov.ph`;
    const createMember = await request('POST', '/responder/members', {
      full_name: 'PatrolmanReyes Field Unit',
      email: uniqueEmail,
      phone_number: '09171239876',
      password: 'password123',
      responder_rank: 'MEMBER',
    }, pnpLogin.data.token);
    console.log('12. POST /responder/members (Create MEMBER) ->', createMember.status, createMember.data.member?.email);
    if (createMember.status !== 201) {
      throw new Error(`Failed creating agency member: ${JSON.stringify(createMember.data)}`);
    }

    const createCoHead = await request('POST', '/responder/members', {
      full_name: 'PSMS Co-Commander Valencia',
      email: `pnp.head.${Date.now()}@arms.gov.ph`,
      phone_number: '09179998877',
      password: 'password123',
      responder_rank: 'HEAD',
    }, pnpLogin.data.token);
    console.log('13. POST /responder/members (Create HEAD) ->', createCoHead.status, createCoHead.data.member?.responder_rank);
    if (createCoHead.status !== 201 || createCoHead.data.member?.responder_rank !== 'HEAD') {
      throw new Error(`Failed creating co-head account: ${JSON.stringify(createCoHead.data)}`);
    }

    if (reportId) {
      const assignRes = await request('POST', '/responder/assign-member', {
        report_id: reportId,
        member_id: createMember.data.member?.id,
        member_name: createMember.data.member?.full_name,
        member_email: uniqueEmail,
      }, pnpLogin.data.token);
      console.log('14. POST /responder/assign-member (PNP HEAD -> report) ->', assignRes.status, assignRes.data.assigned_member?.name);
      if (assignRes.status !== 200) {
        throw new Error(`Failed assigning member to report: ${JSON.stringify(assignRes.data)}`);
      }
    }

    const dispatches = await request('GET', '/responder/dispatches', null, pnpLogin.data.token);
    console.log('15. GET /responder/dispatches (PNP) ->', dispatches.status, 'count:', dispatches.data.dispatches?.length);

    // Log in as newly created MEMBER and confirm RBAC blocks member creation / report assignment
    const memberLogin = await request('POST', '/auth/responder/login', {
      email: uniqueEmail,
      password: 'password123',
    });
    console.log(
      '16. POST /auth/responder/login (New PNP MEMBER) ->',
      memberLogin.status,
      'rank:',
      memberLogin.data.user?.responder_rank,
      'isHead:',
      memberLogin.data.user?.is_agency_head
    );
    if (memberLogin.status !== 200 || memberLogin.data.user?.responder_rank !== 'MEMBER') {
      throw new Error('New member login failed or had wrong rank');
    }

    const memberTryCreate = await request('POST', '/responder/members', {
      full_name: 'Unauthorized Create',
      email: `unauth.${Date.now()}@arms.gov.ph`,
      password: 'password123',
    }, memberLogin.data.token);
    console.log('17. POST /responder/members as MEMBER (expect 403) ->', memberTryCreate.status);
    if (memberTryCreate.status !== 403) {
      throw new Error(`Expected 403 when MEMBER creates account, got ${memberTryCreate.status}`);
    }

    if (reportId) {
      const memberTryAssign = await request('POST', '/responder/assign-member', {
        report_id: reportId,
        member_email: uniqueEmail,
      }, memberLogin.data.token);
      console.log('18. POST /responder/assign-member as MEMBER (expect 403) ->', memberTryAssign.status);
      if (memberTryAssign.status !== 403) {
        throw new Error(`Expected 403 when MEMBER assigns report, got ${memberTryAssign.status}`);
      }
    }
  }

  console.log('[ARMS Smoke Test] Completed.');
}

run().catch((err) => {
  console.error('[ARMS Smoke Test] Failed:', err.message);
  process.exit(1);
});
