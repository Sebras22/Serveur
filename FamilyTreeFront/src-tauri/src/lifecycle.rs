use std::process::Child;

#[cfg(windows)]
mod job {
    use std::os::windows::io::AsRawHandle;
    use std::process::Child;
    use std::sync::OnceLock;
    use windows_sys::Win32::Foundation::HANDLE;
    use windows_sys::Win32::System::JobObjects::{
        AssignProcessToJobObject, CreateJobObjectW, JobObjectExtendedLimitInformation, SetInformationJobObject,
        JOBOBJECT_EXTENDED_LIMIT_INFORMATION, JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE,
    };

    struct Job(HANDLE);

    unsafe impl Send for Job {}
    unsafe impl Sync for Job {}

    static JOB: OnceLock<Option<Job>> = OnceLock::new();

    fn create() -> Option<Job> {
        unsafe {
            let handle = CreateJobObjectW(std::ptr::null(), std::ptr::null());
            if handle.is_null() {
                return None;
            }
            let mut info: JOBOBJECT_EXTENDED_LIMIT_INFORMATION = std::mem::zeroed();
            info.BasicLimitInformation.LimitFlags = JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE;
            let size = std::mem::size_of::<JOBOBJECT_EXTENDED_LIMIT_INFORMATION>() as u32;
            let configured = SetInformationJobObject(
                handle,
                JobObjectExtendedLimitInformation,
                &info as *const _ as *const core::ffi::c_void,
                size,
            );
            if configured == 0 {
                return None;
            }
            Some(Job(handle))
        }
    }

    pub fn attach(child: &Child) -> bool {
        match JOB.get_or_init(create) {
            Some(job) => unsafe { AssignProcessToJobObject(job.0, child.as_raw_handle() as HANDLE) != 0 },
            None => false,
        }
    }
}

#[cfg(windows)]
pub fn bind_to_app(child: &Child) -> bool {
    job::attach(child)
}

#[cfg(not(windows))]
pub fn bind_to_app(_child: &Child) -> bool {
    false
}

#[cfg(all(test, windows))]
mod tests {
    use super::*;
    use std::process::{Command, Stdio};

    #[test]
    fn child_can_be_bound_to_the_application() {
        let mut child = Command::new("cmd")
            .args(["/C", "ping -n 20 127.0.0.1"])
            .stdout(Stdio::null())
            .spawn()
            .unwrap();
        assert!(bind_to_app(&child));
        let _ = child.kill();
        let _ = child.wait();
    }
}
