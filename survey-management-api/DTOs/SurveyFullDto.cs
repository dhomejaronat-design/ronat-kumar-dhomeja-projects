namespace SurveyAPI.DTOs
{
    public class SurveyFullDto
    {
        public int Id { get; set; }
        public string Title { get; set; } = "";
        public string? Description { get; set; }
        public int ResearcherId { get; set; }
        public DateTime CreatedAt { get; set; }
        public List<QuestionDetailsDto> Questions { get; set; } = new();
    }

    public class QuestionDetailsDto
    {
        public int Id { get; set; }
        public string QuestionText { get; set; } = "";
        public string QuestionType { get; set; } = "";
        public bool IsRequired { get; set; }
        public int OrderNumber { get; set; }
        public List<QuestionOptionDetailsDto> QuestionOptions { get; set; } = new();
    }

    public class QuestionOptionDetailsDto
    {
        public int Id { get; set; }
        public string OptionText { get; set; } = "";
    }
}