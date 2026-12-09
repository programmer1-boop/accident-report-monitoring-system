const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const bcrypt = require('bcryptjs');

/**
 * Runtime User Store used automatically when PostgreSQL is not yet configured/running,
 * supporting Citizen, Super Admin, Agency Head Accounts (HEAD), and Agency Member Accounts (MEMBER).
 */
const storePath = path.join(__dirname, '..', '..', 'uploads', '.arms_runtime_users.json');

const DEFAULT_HASH = bcrypt.hashSync('password123', 10);

function buildSeedUsers() {
  const now = new Date().toISOString();
  return [
    {
      id: '00000000-0000-4000-8000-000000000001',
      full_name: 'Juan Citizen',
      email: 'citizen@arms.gov.ph',
      phone_number: '09170000001',
      address: 'Poblacion, Valencia City, Bukidnon',
      role: 'CITIZEN',
      responder_rank: null,
      account_status: 'ACTIVE',
      agency_type: 'CITIZEN',
      agency: null,
      password_hash: DEFAULT_HASH,
      created_at: now
    },
    {
      id: '00000000-0000-4000-8000-000000000002',
      full_name: 'PNP Station Head Commander',
      email: 'pnp@arms.gov.ph',
      phone_number: '0888281221',
      address: 'Poblacion East, Valencia City',
      role: 'RESPONDER',
      responder_rank: 'HEAD',
      account_status: 'ACTIVE',
      agency_type: 'PNP',
      agency: 'Philippine National Police (PNP) Valencia Station',
      password_hash: DEFAULT_HASH,
      created_at: now
    },
    {
      id: '00000000-0000-4000-8000-000000000012',
      full_name: 'Patrolman Marco Reyes (PNP)',
      email: 'pnp.member@arms.gov.ph',
      phone_number: '09171001221',
      address: 'Poblacion East, Valencia City',
      role: 'RESPONDER',
      responder_rank: 'MEMBER',
      account_status: 'ACTIVE',
      agency_type: 'PNP',
      agency: 'Philippine National Police (PNP) Valencia Station',
      password_hash: DEFAULT_HASH,
      created_at: now
    },
    {
      id: '00000000-0000-4000-8000-000000000003',
      full_name: 'Red Cross Chapter Head',
      email: 'redcross@arms.gov.ph',
      phone_number: '0888281234',
      address: 'Poblacion, Valencia City',
      role: 'RESPONDER',
      responder_rank: 'HEAD',
      account_status: 'ACTIVE',
      agency_type: 'RED_CROSS',
      agency: 'Philippine Red Cross - Bukidnon Chapter',
      password_hash: DEFAULT_HASH,
      created_at: now
    },
    {
      id: '00000000-0000-4000-8000-000000000013',
      full_name: 'EMT Sofia Cruz (Red Cross)',
      email: 'redcross.member@arms.gov.ph',
      phone_number: '09171001234',
      address: 'Poblacion, Valencia City',
      role: 'RESPONDER',
      responder_rank: 'MEMBER',
      account_status: 'ACTIVE',
      agency_type: 'RED_CROSS',
      agency: 'Philippine Red Cross - Bukidnon Chapter',
      password_hash: DEFAULT_HASH,
      created_at: now
    },
    {
      id: '00000000-0000-4000-8000-000000000004',
      full_name: 'Valencia Fire Marshal (Head)',
      email: 'fire@arms.gov.ph',
      phone_number: '0888281119',
      address: 'Sayre Highway North, Valencia City',
      role: 'RESPONDER',
      responder_rank: 'HEAD',
      account_status: 'ACTIVE',
      agency_type: 'BFP',
      agency: 'Valencia City Fire Station (BFP)',
      password_hash: DEFAULT_HASH,
      created_at: now
    },
    {
      id: '00000000-0000-4000-8000-000000000014',
      full_name: 'FO1 Carlo Mendoza (Fire Station)',
      email: 'fire.member@arms.gov.ph',
      phone_number: '09171001119',
      address: 'Sayre Highway North, Valencia City',
      role: 'RESPONDER',
      responder_rank: 'MEMBER',
      account_status: 'ACTIVE',
      agency_type: 'BFP',
      agency: 'Valencia City Fire Station (BFP)',
      password_hash: DEFAULT_HASH,
      created_at: now
    },
    {
      id: '00000000-0000-4000-8000-000000000006',
      full_name: 'Medical Center ER Head',
      email: 'medical@arms.gov.ph',
      phone_number: '0888285555',
      address: 'Bagontaas Highway, Valencia City',
      role: 'RESPONDER',
      responder_rank: 'HEAD',
      account_status: 'ACTIVE',
      agency_type: 'MEDICAL_EMS',
      agency: 'Valencia Medical Center',
      password_hash: DEFAULT_HASH,
      created_at: now
    },
    {
      id: '00000000-0000-4000-8000-000000000016',
      full_name: 'Dr. Elena Santos (ER Member)',
      email: 'medical.member@arms.gov.ph',
      phone_number: '09171005555',
      address: 'Bagontaas Highway, Valencia City',
      role: 'RESPONDER',
      responder_rank: 'MEMBER',
      account_status: 'ACTIVE',
      agency_type: 'MEDICAL_EMS',
      agency: 'Valencia Medical Center',
      password_hash: DEFAULT_HASH,
      created_at: now
    },
    {
      id: '00000000-0000-4000-8000-000000000007',
      full_name: 'System Super Admin',
      email: 'admin@arms.gov.ph',
      phone_number: '09170000999',
      address: 'Valencia City Hall',
      role: 'SUPER_ADMIN',
      responder_rank: null,
      account_status: 'ACTIVE',
      agency_type: 'SUPER_ADMIN',
      agency: 'ARMS System Administration',
      password_hash: DEFAULT_HASH,
      created_at: now
    }
  ];
}

function loadUsers() {
  try {
    if (fs.existsSync(storePath)) {
      const parsed = JSON.parse(fs.readFileSync(storePath, 'utf8'));
      if (Array.isArray(parsed) && parsed.length > 0) return parsed;
    }
  } catch (_) {}
  const seeded = buildSeedUsers();
  saveUsers(seeded);
  return seeded;
}

let users = loadUsers();

function saveUsers(list) {
  try {
    const dir = path.dirname(storePath);
    if (!fs.existsSync(dir)) fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(storePath, JSON.stringify(list, null, 2), 'utf8');
  } catch (_) {}
}

function findByLogin(identifier) {
  if (!identifier) return null;
  const raw = String(identifier).trim();
  const lower = raw.toLowerCase();
  const withDomain = lower.includes('@') ? lower : `${lower}@arms.gov.ph`;
  return users.find(
    (u) =>
      (u.email && u.email.toLowerCase() === lower) ||
      (u.email && u.email.toLowerCase() === withDomain) ||
      (u.phone_number && u.phone_number === raw)
  ) || null;
}

function findById(id) {
  return users.find((u) => String(u.id) === String(id)) || null;
}

function createUser({
  full_name,
  email,
  phone_number,
  address,
  role = 'CITIZEN',
  responder_rank = null,
  agency_type = 'CITIZEN',
  agency = null,
  password_hash
}) {
  const normalizedRank = role === 'RESPONDER'
    ? (String(responder_rank || 'MEMBER').toUpperCase() === 'HEAD' ? 'HEAD' : 'MEMBER')
    : null;
  const created = {
    id: crypto.randomUUID(),
    full_name,
    email: String(email).toLowerCase(),
    phone_number: phone_number || null,
    address: address || '',
    role,
    responder_rank: normalizedRank,
    account_status: 'ACTIVE',
    agency_type,
    agency,
    password_hash,
    created_at: new Date().toISOString()
  };
  users.unshift(created);
  saveUsers(users);
  return created;
}

function listByAgency(agencyType) {
  const target = String(agencyType || '').toUpperCase().trim();
  return users
    .filter((u) => u.role === 'RESPONDER' && String(u.agency_type || '').toUpperCase() === target)
    .map(({ password_hash, ...rest }) => rest);
}

function updatePassword(userId, newHash) {
  const u = findById(userId);
  if (!u) return false;
  u.password_hash = newHash;
  saveUsers(users);
  return true;
}

function updateStatus(userId, newStatus) {
  const u = findById(userId);
  if (!u) return null;
  u.account_status = newStatus;
  saveUsers(users);
  return u;
}

function updateProfile(userId, patch = {}) {
  const u = findById(userId);
  if (!u) return null;
  if (patch.full_name !== undefined && patch.full_name !== null && String(patch.full_name).trim()) {
    u.full_name = String(patch.full_name).trim();
  }
  if (patch.phone_number !== undefined && patch.phone_number !== null) {
    u.phone_number = String(patch.phone_number).trim();
  }
  if (patch.address !== undefined && patch.address !== null) {
    u.address = String(patch.address).trim();
  }
  if (patch.avatar_url !== undefined && patch.avatar_url !== null) {
    u.avatar_url = String(patch.avatar_url).trim();
  }
  saveUsers(users);
  return u;
}

function listAllPublic() {
  return users.map(({ password_hash, ...rest }) => rest);
}

module.exports = {
  findByLogin,
  findById,
  createUser,
  listByAgency,
  updatePassword,
  updateStatus,
  updateProfile,
  listAllPublic
};
