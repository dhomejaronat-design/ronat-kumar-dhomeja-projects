namespace SurveyAPI.DTOs
{
    public class SurveyCreateDto
    {
        public string Title { get; set; } = "";
        public string? Description { get; set; }
        public int ResearcherId { get; set; }
    }
}