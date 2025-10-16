USE hms;

INSERT INTO departments (name, description) VALUES
  ('General Medicine','Primary care and general health'),
  ('Cardiology','Heart-related conditions'),
  ('Orthopedics','Bones and joints')
ON DUPLICATE KEY UPDATE description=VALUES(description);

INSERT INTO rooms (room_number, type, status) VALUES
  ('101','General','available'),
  ('102','ICU','available'),
  ('201','General','occupied')
ON DUPLICATE KEY UPDATE type=VALUES(type), status=VALUES(status);

INSERT INTO employees (name, role, phone, department_id) VALUES
  ('Dr. Alice Smith','Doctor','+1-555-1001', 2),
  ('Nurse Bob','Nurse','+1-555-1002', 1),
  ('Reception Jane','Staff','+1-555-1003', 1);

-- demo user: username: admin / password: admin (sha256 for demo; replace in prod)
INSERT INTO users (username, password_hash, role)
VALUES ('admin', SHA2('admin', 256), 'admin')
ON DUPLICATE KEY UPDATE role='admin';

-- Kerala-focused sample data
-- Employees (Kerala names)
INSERT INTO employees (name, role, phone, department_id) VALUES
  ('Dr. A. Nair','Doctor','+91-98470-10010', 2),
  ('Dr. Meera Menon','Doctor','+91-98950-22033', 1),
  ('Nurse S. Pillai','Nurse','+91-97450-44556', 1),
  ('Nurse R. Varma','Nurse','+91-94950-66778', 3),
  ('Attendee K. Kurup','Staff','+91-80780-88990', 1);

-- Rooms with typical types
INSERT INTO rooms (room_number, type, status) VALUES
  ('KOC-301','General','available'),
  ('TVM-ICU-01','ICU','available'),
  ('CLT-202','General','available')
ON DUPLICATE KEY UPDATE type=VALUES(type), status=VALUES(status);

-- Patients from Kerala (names/addresses/phones)
INSERT INTO patients (name, age, gender, phone, address, status)
VALUES
  ('Arjun Nair', 28, 'Male',   '+91-98470-11111', 'Pattom, Thiruvananthapuram, Kerala', 'admitted'),
  ('Meera Menon', 34, 'Female','+91-98950-22222', 'Kadavanthra, Kochi, Ernakulam, Kerala', 'admitted'),
  ('Anjali Pillai', 22, 'Female','+91-97450-33333', 'Kozhikode Beach, Kozhikode, Kerala', 'admitted'),
  ('Sanjay Kumar', 40, 'Male', '+91-94950-44444', 'Poothole, Thrissur, Kerala', 'admitted'),
  ('Lakshmi Warrier', 31, 'Female','+91-80780-55555', 'Alappuzha Town, Alappuzha, Kerala', 'admitted'),
  ('Vivek Varma', 45, 'Male',  '+91-95670-66666', 'Asramam, Kollam, Kerala', 'admitted'),
  ('Neha Namboodiri', 27, 'Female','+91-96330-77777', 'Kanjikuzhy, Kottayam, Kerala', 'admitted'),
  ('Rahul Krishnan', 36, 'Male','+91-94470-88888', 'Stadium Bypass, Palakkad, Kerala', 'admitted'),
  ('Fathima Rahman', 29, 'Female','+91-98090-99999', 'Manjeri, Malappuram, Kerala', 'admitted'),
  ('Anand Das', 33, 'Male',    '+91-97440-12345', 'Thalassery, Kannur, Kerala', 'admitted');

