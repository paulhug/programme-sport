"""Read-only Windows admission and a closed client for an EXISTING ADB server.

No adb executable is started, even when a server disappears. The Windows probes
are deliberately separate from pure admission so offline tests cannot become a
claim that ACLs or process ownership were measured on Windows.
"""
import ctypes
from ctypes import wintypes as w
import hashlib
import ntpath
import os
from pathlib import Path
import re
import socket
import struct

from contract import Refused, require

ACCOUNT = 'LOCAL_ACCOUNT_REFUSED'
ACL = 'LOCAL_ACL_REFUSED'
SERVER = 'ADB_SERVER_NOT_APPROVED'
UNVERIFIED = 'LOCAL_SECURITY_UNVERIFIED'
SID = re.compile(r'S-1-5-21-(?:[0-9]+-){3}[0-9]+\Z')
SYSTEM = 'S-1-5-18'
ADMINS = 'S-1-5-32-544'
WRITE = 0x40000000 | 0x10000000 | 0x000D0000 | 0x00000156
REPLACE_CHILD = 0x40000000 | 0x10000000 | 0x000D0000 | 0x40
PROPERTIES = frozenset(('ro.product.model', 'ro.build.version.release',
                        'ro.build.version.sdk', 'ro.product.cpu.abilist'))


def same_path(left, right):
    return ntpath.normcase(ntpath.normpath(left)) == ntpath.normcase(ntpath.normpath(right))


def account_admitted(observed, expected):
    require(type(observed) is dict and observed.get('sid') == expected and
            observed.get('administrator') is False and observed.get('elevated') is False, ACCOUNT)


def acl_admitted(observed, trusted, *, ancestor=False):
    require(type(observed) is dict and observed.get('owner') in trusted and
            observed.get('reparse') is False and observed.get('localFixedDrive') is True and
            observed.get('daclPresent') is True and type(observed.get('aces')) is list, ACL)
    # Controls require an actual DACL. Inherited permissions are inspected too;
    # structural permissions on every ancestor prevent replacement from above.
    mask = REPLACE_CHILD if ancestor else WRITE
    require(bool(observed['aces']), ACL)
    for ace in observed['aces']:
        require(type(ace) is dict and type(ace.get('type')) is int and ace['type'] in (0, 1) and
                type(ace.get('mask')) is int and 0 <= ace['mask'] <= 0xFFFFFFFF and
                type(ace.get('sid')) is str and bool(ace['sid']), ACL)
        # Do not infer safety from a deny ACE or attempt a partial access check.
        # Any non-trusted write grant is conservatively refused, even if denied.
        if ace['type'] == 0 and ace['mask'] & mask:
            require(ace['sid'] in trusted, ACL)


def server_admitted(observed, expected, image):
    require(type(observed) is dict and type(observed.get('pid')) is int and
            observed['pid'] == expected['adbServerPid'] and observed.get('ownerSid') == expected['adbServerOwnerSid'] and
            observed.get('startedFiletime') == expected['adbServerStartedFiletime'] and
            observed.get('alive') is True and observed.get('imageSha256') == expected['adbServerImageSha256'] and
            type(observed.get('image')) is str and same_path(observed['image'], image), SERVER)


class WindowsProbe:
    """Standard Windows APIs only. Every inaccessible/ambiguous observation refuses."""
    def __init__(self):
        require(os.name == 'nt', UNVERIFIED)
        self.k = ctypes.WinDLL('kernel32', use_last_error=True)
        self.a = ctypes.WinDLL('advapi32', use_last_error=True)
        self.ip = ctypes.WinDLL('iphlpapi', use_last_error=True)
        self.k.GetCurrentProcess.restype = w.HANDLE
        self.k.OpenProcess.argtypes = (w.DWORD, w.BOOL, w.DWORD)
        self.k.OpenProcess.restype = w.HANDLE
        self.k.CloseHandle.argtypes = (w.HANDLE,)
        self.k.LocalFree.argtypes = (w.HLOCAL,)
        self.k.GetFileAttributesW.argtypes = (w.LPCWSTR,)
        self.k.GetFileAttributesW.restype = w.DWORD
        self.k.GetDriveTypeW.argtypes = (w.LPCWSTR,)
        self.k.WaitForSingleObject.argtypes = (w.HANDLE, w.DWORD)
        self.k.WaitForSingleObject.restype = w.DWORD
        self.k.QueryFullProcessImageNameW.argtypes = (w.HANDLE, w.DWORD, w.LPWSTR, ctypes.POINTER(w.DWORD))
        self.k.GetProcessTimes.argtypes = (w.HANDLE,) + (ctypes.POINTER(w.FILETIME),) * 4
        self.a.OpenProcessToken.argtypes = (w.HANDLE, w.DWORD, ctypes.POINTER(w.HANDLE))
        self.a.GetTokenInformation.argtypes = (w.HANDLE, ctypes.c_int, w.LPVOID, w.DWORD, ctypes.POINTER(w.DWORD))
        self.a.ConvertSidToStringSidW.argtypes = (w.LPVOID, ctypes.POINTER(w.LPWSTR))
        self.a.ConvertStringSidToSidW.argtypes = (w.LPCWSTR, ctypes.POINTER(w.LPVOID))
        self.a.CheckTokenMembership.argtypes = (w.HANDLE, w.LPVOID, ctypes.POINTER(w.BOOL))
        self.a.GetNamedSecurityInfoW.argtypes = (w.LPWSTR, w.DWORD, w.DWORD,
            ctypes.POINTER(w.LPVOID), w.LPVOID, ctypes.POINTER(w.LPVOID), w.LPVOID, ctypes.POINTER(w.LPVOID))
        self.a.GetSecurityDescriptorControl.argtypes = (w.LPVOID, ctypes.POINTER(w.WORD), ctypes.POINTER(w.DWORD))
        self.a.GetAclInformation.argtypes = (w.LPVOID, w.LPVOID, w.DWORD, ctypes.c_int)
        self.a.GetAce.argtypes = (w.LPVOID, w.DWORD, ctypes.POINTER(w.LPVOID))
        self.ip.GetExtendedTcpTable.argtypes = (w.LPVOID, ctypes.POINTER(w.DWORD), w.BOOL, w.ULONG, ctypes.c_int, w.ULONG)

    def sid(self, pointer):
        text = w.LPWSTR()
        require(bool(self.a.ConvertSidToStringSidW(pointer, ctypes.byref(text))), UNVERIFIED)
        try:
            return text.value
        finally:
            self.k.LocalFree(ctypes.cast(text, w.HLOCAL))

    def token(self, process):
        token = w.HANDLE()
        require(bool(self.a.OpenProcessToken(process, 8, ctypes.byref(token))), UNVERIFIED)
        return token

    def token_user(self, token):
        size = w.DWORD()
        self.a.GetTokenInformation(token, 1, None, 0, ctypes.byref(size))
        require(0 < size.value <= 65536, UNVERIFIED)
        buffer = ctypes.create_string_buffer(size.value)
        require(bool(self.a.GetTokenInformation(token, 1, buffer, size, ctypes.byref(size))), UNVERIFIED)
        return self.sid(ctypes.cast(buffer, ctypes.POINTER(w.LPVOID))[0])

    def administrator_group(self, token):
        # A UAC-filtered administrator still has a deny-only Administrators SID.
        # CheckTokenMembership alone would incorrectly admit that account.
        class Group(ctypes.Structure):
            _fields_ = [('sid', w.LPVOID), ('attributes', w.DWORD)]
        size = w.DWORD()
        self.a.GetTokenInformation(token, 2, None, 0, ctypes.byref(size))
        require(0 < size.value <= 65536, UNVERIFIED)
        buffer = ctypes.create_string_buffer(size.value)
        require(bool(self.a.GetTokenInformation(token, 2, buffer, size, ctypes.byref(size))), UNVERIFIED)
        count = ctypes.cast(buffer, ctypes.POINTER(w.DWORD))[0]
        offset = (ctypes.sizeof(w.DWORD) + ctypes.alignment(Group) - 1) // ctypes.alignment(Group) * ctypes.alignment(Group)
        require(count <= 1024 and offset + count * ctypes.sizeof(Group) <= size.value, UNVERIFIED)
        groups = (Group * count).from_buffer(buffer, offset)
        return any(self.sid(group.sid) == ADMINS for group in groups)

    def account(self):
        token = self.token(self.k.GetCurrentProcess())
        admin_sid = w.LPVOID()
        try:
            require(bool(self.a.ConvertStringSidToSidW(ADMINS, ctypes.byref(admin_sid))), UNVERIFIED)
            member = w.BOOL()
            require(bool(self.a.CheckTokenMembership(None, admin_sid, ctypes.byref(member))), UNVERIFIED)
            elevation = w.DWORD(); size = w.DWORD()
            require(bool(self.a.GetTokenInformation(token, 20, ctypes.byref(elevation),
                ctypes.sizeof(elevation), ctypes.byref(size))), UNVERIFIED)
            return dict(sid=self.token_user(token), administrator=bool(member.value) or self.administrator_group(token),
                        elevated=bool(elevation.value))
        finally:
            if admin_sid: self.k.LocalFree(admin_sid)
            self.k.CloseHandle(token)

    def acl(self, path):
        drive, tail = ntpath.splitdrive(path)
        require(re.fullmatch('[A-Za-z]:', drive) and tail.startswith('\\'), ACL)
        attributes = self.k.GetFileAttributesW(path)
        require(attributes != 0xFFFFFFFF, ACL)
        owner = w.LPVOID(); dacl = w.LPVOID(); descriptor = w.LPVOID()
        code = self.a.GetNamedSecurityInfoW(path, 1, 5, ctypes.byref(owner), None,
            ctypes.byref(dacl), None, ctypes.byref(descriptor))
        require(code == 0 and bool(descriptor), ACL)
        try:
            control = w.WORD(); revision = w.DWORD()
            require(bool(self.a.GetSecurityDescriptorControl(descriptor, ctypes.byref(control), ctypes.byref(revision))), ACL)
            require(bool(owner) and bool(dacl), ACL)
            # ACL_SIZE_INFORMATION: AceCount, AclBytesInUse, AclBytesFree.
            info = (w.DWORD * 3)()
            require(bool(self.a.GetAclInformation(dacl, info, ctypes.sizeof(info), 2)) and info[0] <= 256, ACL)
            aces = []
            for index in range(info[0]):
                ace = w.LPVOID()
                require(bool(self.a.GetAce(dacl, index, ctypes.byref(ace))) and bool(ace), ACL)
                header = ctypes.string_at(ace, 4)
                kind, flags, length = struct.unpack('<BBH', header)
                require(kind in (0, 1) and length >= 16, ACL)
                mask = struct.unpack('<I', ctypes.string_at(ace.value + 4, 4))[0]
                aces.append(dict(type=kind, mask=mask, sid=self.sid(ace.value + 8)))
            return dict(owner=self.sid(owner), reparse=bool(attributes & 0x400),
                localFixedDrive=self.k.GetDriveTypeW(drive + '\\') == 3,
                daclPresent=bool(control.value & 4), aces=aces)
        finally:
            self.k.LocalFree(descriptor)

    def tcp(self):
        size = w.DWORD()
        require(self.ip.GetExtendedTcpTable(None, ctypes.byref(size), False, 2, 5, 0) == 122 and
                4 <= size.value <= 4 * 1024 * 1024, SERVER)
        data = ctypes.create_string_buffer(size.value)
        require(self.ip.GetExtendedTcpTable(data, ctypes.byref(size), False, 2, 5, 0) == 0, SERVER)
        raw = data.raw[:size.value]; count = struct.unpack_from('<I', raw)[0]
        require(4 + count * 24 <= len(raw), SERVER)
        rows = []
        for index in range(count):
            state, local, lp, remote, rp, pid = struct.unpack_from('<6I', raw, 4 + index * 24)
            rows.append(dict(state=state, local=socket.inet_ntoa(struct.pack('<I', local)),
                port=socket.ntohs(lp & 0xFFFF), remote=socket.inet_ntoa(struct.pack('<I', remote)),
                remotePort=socket.ntohs(rp & 0xFFFF), pid=pid))
        return rows

    def listener_pid(self, port):
        rows = self.tcp()
        found = [r['pid'] for r in rows if r['state'] == 2 and r['port'] == port]
        local = [r['pid'] for r in rows if r['state'] == 2 and r['port'] == port and r['local'] == '127.0.0.1']
        require(len(found) == 1 and found == local, SERVER)
        return found[0]

    def peer_pid(self, port, client_port):
        found = [r['pid'] for r in self.tcp() if r['state'] == 5 and r['local'] == '127.0.0.1' and
                 r['port'] == port and r['remote'] == '127.0.0.1' and r['remotePort'] == client_port]
        require(len(found) == 1, SERVER)
        return found[0]

    def process(self, pid):
        handle = self.k.OpenProcess(0x00101000, False, pid)
        require(bool(handle), SERVER)
        token = None
        try:
            require(self.k.WaitForSingleObject(handle, 0) == 258, SERVER)
            path = ctypes.create_unicode_buffer(32768); size = w.DWORD(len(path))
            require(bool(self.k.QueryFullProcessImageNameW(handle, 0, path, ctypes.byref(size))), SERVER)
            times = [w.FILETIME() for _ in range(4)]
            require(bool(self.k.GetProcessTimes(handle, *(ctypes.byref(v) for v in times))), SERVER)
            token = self.token(handle)
            return dict(pid=pid, ownerSid=self.token_user(token), image=path.value,
                imageSha256=hashlib.sha256(Path(path.value).read_bytes()).hexdigest(), alive=True,
                startedFiletime=str(times[0].dwHighDateTime << 32 | times[0].dwLowDateTime))
        finally:
            if token: self.k.CloseHandle(token)
            self.k.CloseHandle(handle)


class LocalSecurity:
    def __init__(self, config, native_policy, probe=None, connect=None):
        self.config, self.native = config, native_policy
        self.probe = probe if probe is not None else WindowsProbe()
        self.connect = connect if connect is not None else socket.create_connection
        expected = config.get('localSecurity')
        require(type(expected) is dict and set(expected) == {'executorSid', 'controllerOwnerSid', 'adbServerOwnerSid', 'adbServerPid',
            'adbServerStartedFiletime', 'adbServerImageSha256'}, UNVERIFIED)
        require(all(type(expected[k]) is str and SID.fullmatch(expected[k]) for k in ('executorSid', 'controllerOwnerSid')) and
            expected['executorSid'] != expected['controllerOwnerSid'], ACCOUNT)
        # Reuse the existing server owned by either already approved principal;
        # never discover or silently substitute an arbitrary third-party owner.
        require(type(expected['adbServerOwnerSid']) is str and expected['adbServerOwnerSid'] in
            {expected['executorSid'], expected['controllerOwnerSid']}, SERVER)
        require(type(expected['adbServerPid']) is int and expected['adbServerPid'] > 0 and
            type(expected['adbServerStartedFiletime']) is str and re.fullmatch('[0-9]{1,20}', expected['adbServerStartedFiletime']) and
            type(expected['adbServerImageSha256']) is str and re.fullmatch('[0-9a-f]{64}', expected['adbServerImageSha256']), SERVER)
        require(config.get('adbReadOnlyServerApproved') is True and config.get('allowResultComment') is False, UNVERIFIED)
        match = re.fullmatch(r'tcp:127\.0\.0\.1:([0-9]{4,5})', config.get('adbServerSocket', ''))
        require(match and 1024 <= int(match[1]) <= 65535, SERVER)
        self.expected = expected; self.port = int(match[1])
        self.image = ntpath.join(native_policy['sdk'], 'platform-tools', 'adb.exe')
        self.trusted = {SYSTEM, ADMINS, expected['controllerOwnerSid']}
        root = config.get('controlRoot')
        require(type(root) is str and ntpath.isabs(root), ACL)
        paths = [root, config.get('_localConfigPath'), config.get('policyPath'), config.get('nativePolicyPath'),
                 config.get('preflightPath'), ntpath.join(root, 'worker.py'), ntpath.join(root, 'contract.py'),
                 ntpath.join(root, 'result_receiver.py'), ntpath.join(root, 'local_security.py'), config.get('pythonExe'),
                 config.get('ghExe'), config.get('ghConfigDir'), native_policy.get('git')]
        require(all(type(path) is str and ntpath.isabs(path) for path in paths), ACL)
        self.paths = set(paths)
        self.ancestors = set()
        for path in paths:
            parent = ntpath.dirname(path)
            while parent:
                self.ancestors.add(parent)
                higher = ntpath.dirname(parent)
                if higher == parent: break
                parent = higher
        self.recheck()

    def recheck(self):
        try:
            account_admitted(self.probe.account(), self.expected['executorSid'])
            for path in sorted(self.paths):
                acl_admitted(self.probe.acl(path), self.trusted)
            for path in sorted(self.ancestors - self.paths):
                acl_admitted(self.probe.acl(path), self.trusted, ancestor=True)
            pid = self.probe.listener_pid(self.port)
            server_admitted(self.probe.process(pid), self.expected, self.image)
        except Refused:
            raise
        except Exception:
            raise Refused(UNVERIFIED) from None

    @staticmethod
    def _exact(connection, count):
        result = bytearray()
        while len(result) < count:
            part = connection.recv(count - len(result))
            require(bool(part), SERVER); result.extend(part)
        return bytes(result)

    def _request(self, connection, command, *, sized=False):
        # command comes only from the fixed cases in adb(), never GitHub fields.
        self.recheck()
        raw = command.encode('ascii')
        connection.sendall(f'{len(raw):04x}'.encode('ascii') + raw)
        require(self._exact(connection, 4) == b'OKAY', SERVER)
        if sized:
            size_bytes = self._exact(connection, 4)
            require(re.fullmatch(b'[0-9a-fA-F]{4}', size_bytes), SERVER)
            size = int(size_bytes, 16); require(size <= 8192, SERVER)
            return self._exact(connection, size).decode('ascii')

    def adb(self, *args):
        if args == ('devices',):
            command = 'host:devices'; serial = prop = None
        else:
            require(len(args) in (3, 5) and args[0] == '-s' and type(args[1]) is str and
                    re.fullmatch('[A-Za-z0-9._:-]{1,100}', args[1]), SERVER)
            serial = args[1]
            if args[2:] == ('get-state',):
                command = f'host-serial:{serial}:get-state'; prop = None
            else:
                require(len(args) == 5 and args[2:4] == ('shell', 'getprop') and args[4] in PROPERTIES, SERVER)
                command = f'host:transport:{serial}'; prop = args[4]
        try:
            self.recheck()
            with self.connect(('127.0.0.1', self.port), timeout=3) as connection:
                connection.settimeout(3)
                peer = self.probe.peer_pid(self.port, connection.getsockname()[1])
                server_admitted(self.probe.process(peer), self.expected, self.image)
                if serial is None:
                    value = 'List of devices attached\n' + self._request(connection, command, sized=True).strip()
                    self.recheck()
                    return value
                if prop is None:
                    value = self._request(connection, command, sized=True).strip()
                    self.recheck()
                    return value
                self._request(connection, command)
                self._request(connection, 'shell:getprop ' + prop)
                output = bytearray()
                while True:
                    part = connection.recv(1024)
                    if not part: break
                    output.extend(part); require(len(output) <= 8192, SERVER)
                self.recheck()
                return output.decode('ascii').strip()
        except Refused:
            raise
        except Exception:
            raise Refused(SERVER) from None
