package id.ac.ecg.mobileedge
import org.junit.Test
import org.junit.Assert.*
import id.ac.ecg.mobileedge.data.ResearchInputProfile
class WindowStartsTest {
 @Test fun tailsAreEndAlignedAndNotPadded(){assertEquals(listOf(0),ResearchInputProfile.starts(1000));assertEquals(listOf(0,1),ResearchInputProfile.starts(1001));assertEquals(listOf(0,999),ResearchInputProfile.starts(1999));assertEquals(listOf(0,1000),ResearchInputProfile.starts(2000));assertEquals(listOf(0,1000,1500),ResearchInputProfile.starts(2500))}
 @Test fun shortRecordsAreRejected(){assertTrue(runCatching{ResearchInputProfile.starts(999)}.isFailure)}
}
